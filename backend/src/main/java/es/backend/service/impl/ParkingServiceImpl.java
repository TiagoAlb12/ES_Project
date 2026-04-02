package es.backend.service.impl;

import es.backend.dto.*;
import es.backend.entity.ParkingEntry;
import es.backend.repositories.ParkingEntryRepository;
import es.backend.service.GateLogService;
import es.backend.service.ParkingService;
import es.backend.service.PaymentGatewayService;
import io.opentelemetry.api.trace.Span;
import io.opentelemetry.api.trace.StatusCode;
import io.opentelemetry.api.trace.Tracer;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.ZoneId;

@Service
@Slf4j
public class ParkingServiceImpl implements ParkingService {

    private final ParkingEntryRepository parkingEntryRepository;
    private final PaymentGatewayService paymentGatewayService;
    private final GateLogService gateLogService;
    private final Tracer tracer;

    public ParkingServiceImpl(ParkingEntryRepository parkingEntryRepository,
                              PaymentGatewayService paymentGatewayService,
                              GateLogService gateLogService,
                              Tracer tracer) {
        this.parkingEntryRepository = parkingEntryRepository;
        this.paymentGatewayService = paymentGatewayService;
        this.gateLogService = gateLogService;
        this.tracer = tracer;
    }

    @Override
    @Transactional
    public ParkingEntry createEntry(PaymentAuthorizationRequest request,
                                    PaymentAuthorizationResponse authResponse) {
        Span span = tracer.spanBuilder("ParkingService.createEntry").startSpan();
        try {
            span.setAttribute("vehicle.license_plate", request.getLicensePlate());
            span.setAttribute("zone.id", request.getParkingZoneId());
            span.setAttribute("payment.transaction_id", authResponse.getTransactionId());

            log.info("Creating parking entry for license plate: {}", request.getLicensePlate());

            parkingEntryRepository.findByLicensePlateAndStatus(
                    request.getLicensePlate(),
                    ParkingEntry.EntryStatus.ACTIVE
            ).ifPresent(existing -> {
                span.setStatus(StatusCode.ERROR, "Vehicle already has an active parking session");
                throw new RuntimeException("Vehicle already has an active parking session");
            });

            ParkingEntry entry = new ParkingEntry();
            entry.setLicensePlate(request.getLicensePlate().replaceAll("-", "").toUpperCase());
            entry.setParkingZoneId(Long.parseLong(request.getParkingZoneId()));
            entry.setEntryTime(LocalDateTime.now(ZoneId.of("Europe/Lisbon")));
            entry.setTransactionId(authResponse.getTransactionId());
            entry.setAuthorizationCode(authResponse.getAuthorizationCode());
            entry.setHoldAmount(request.getAmount());
            entry.setStatus(ParkingEntry.EntryStatus.ACTIVE);

            String last4 = null;
            if (authResponse.getCardLast4() != null && authResponse.getCardLast4().length() > 4) {
                last4 = authResponse.getCardLast4().substring(authResponse.getCardLast4().length() - 4);
            } else if (authResponse.getCardLast4() == null && request.getCardNumber() != null) {
                last4 = request.getCardNumber().substring(request.getCardNumber().length() - 4);
            } else {
                last4 = authResponse.getCardLast4();
            }
            entry.setCardLast4(last4);

            ParkingEntry savedEntry = parkingEntryRepository.save(entry);

            gateLogService.logEntryOpen(savedEntry.getParkingZoneId(), savedEntry.getLicensePlate(), null);
            gateLogService.logEntryClose(savedEntry.getParkingZoneId(), savedEntry.getLicensePlate(), null);

            span.setAttribute("parking_entry.id", savedEntry.getId());
            span.setStatus(StatusCode.OK);
            return savedEntry;
        } catch (Exception e) {
            span.recordException(e);
            span.setStatus(StatusCode.ERROR, "Error creating parking entry");
            throw e;
        } finally {
            span.end();
        }
    }

    @Override
    @Transactional
    public ParkingEntry processExit(String licensePlate, Long parkingZoneId) {
        Span span = tracer.spanBuilder("ParkingService.processExit").startSpan();
        try {
            span.setAttribute("vehicle.license_plate", licensePlate);
            span.setAttribute("zone.id", parkingZoneId);

            String normalizedPlate = licensePlate.replaceAll("-", "").toUpperCase();
            log.info("Processing exit for license plate: {} (normalized: {})", licensePlate, normalizedPlate);

            ParkingEntry entry = parkingEntryRepository.findByLicensePlateAndStatus(
                    normalizedPlate,
                    ParkingEntry.EntryStatus.ACTIVE
            ).orElseThrow(() -> new RuntimeException("No active parking session found"));

            span.setAttribute("parking_entry.id", entry.getId());

            if (!entry.getParkingZoneId().equals(parkingZoneId)) {
                span.setStatus(StatusCode.ERROR, "License plate found in different parking zone");
                throw new RuntimeException("License plate found in different parking zone");
            }

            entry.setExitTime(LocalDateTime.now(ZoneId.of("Europe/Lisbon")));

            BigDecimal hourlyRate = new BigDecimal("2.50");
            BigDecimal finalAmount = calculateParkingFee(entry, hourlyRate);
            entry.setFinalAmount(finalAmount);
            span.setAttribute("payment.final_amount", finalAmount.doubleValue());

            try {
                PaymentCaptureRequest captureRequest = new PaymentCaptureRequest();
                captureRequest.setAmount(finalAmount);
                captureRequest.setReason("Parking fee for " + formatDuration(entry));

                PaymentCaptureResponse captureResponse = paymentGatewayService.capturePayment(
                        entry.getTransactionId(),
                        captureRequest
                );

                entry.setCaptureTransactionId(captureResponse.getTransactionId());
                entry.setStatus(ParkingEntry.EntryStatus.COMPLETED);
                span.setAttribute("payment.capture_transaction_id", captureResponse.getTransactionId());
                log.info("Payment captured successfully. Amount: {}", finalAmount);

            } catch (Exception e) {
                span.recordException(e);
                span.setStatus(StatusCode.ERROR, "Error capturing payment");
                log.error("Error capturing payment", e);
                entry.setStatus(ParkingEntry.EntryStatus.CANCELLED);
                throw new RuntimeException("Payment capture failed: " + e.getMessage());
            }

            ParkingEntry savedEntry = parkingEntryRepository.save(entry);

            gateLogService.logExitOpen(savedEntry.getParkingZoneId(), savedEntry.getLicensePlate(), null);
            gateLogService.logExitClose(savedEntry.getParkingZoneId(), savedEntry.getLicensePlate(), null);

            span.setStatus(StatusCode.OK);
            return savedEntry;
        } catch (Exception e) {
            span.recordException(e);
            span.setStatus(StatusCode.ERROR, "Error processing parking exit");
            throw e;
        } finally {
            span.end();
        }
    }

    @Override
    public ParkingEntry getActiveEntry(String licensePlate) {
        Span span = tracer.spanBuilder("ParkingService.getActiveEntry").startSpan();
        try {
            String normalizedPlate = licensePlate.replaceAll("-", "").toUpperCase();
            span.setAttribute("vehicle.license_plate", normalizedPlate);
            ParkingEntry entry = parkingEntryRepository.findByLicensePlateAndStatus(
                    normalizedPlate,
                    ParkingEntry.EntryStatus.ACTIVE
            ).orElseThrow(() -> new RuntimeException("No active parking session found"));
            span.setAttribute("parking_entry.id", entry.getId());
            return entry;
        } catch (Exception e) {
            span.recordException(e);
            span.setStatus(StatusCode.ERROR, "Error fetching active entry");
            throw e;
        } finally {
            span.end();
        }
    }

    @Override
    public BigDecimal calculateParkingFee(ParkingEntry entry, BigDecimal hourlyRate) {
        Span span = tracer.spanBuilder("ParkingService.calculateParkingFee").startSpan();
        try {
            LocalDateTime entryTime = entry.getEntryTime();
            LocalDateTime exitTime = entry.getExitTime() != null ? entry.getExitTime() : LocalDateTime.now();

            Duration duration = Duration.between(entryTime, exitTime);
            long minutes = duration.toMinutes();

            BigDecimal minuteRate = hourlyRate.divide(new BigDecimal("60"), 4, RoundingMode.HALF_UP);
            BigDecimal total = minuteRate.multiply(new BigDecimal(minutes));

            if (total.compareTo(new BigDecimal("0.50")) < 0) {
                total = new BigDecimal("0.50");
            }
            if (total.compareTo(entry.getHoldAmount()) > 0) {
                total = entry.getHoldAmount();
            }

            span.setAttribute("parking.duration_minutes", minutes);
            span.setAttribute("parking.final_fee", total.doubleValue());
            return total.setScale(2, RoundingMode.HALF_UP);
        } catch (Exception e) {
            span.recordException(e);
            span.setStatus(StatusCode.ERROR, "Error calculating parking fee");
            throw e;
        } finally {
            span.end();
        }
    }

    private String formatDuration(ParkingEntry entry) {
        Duration duration = Duration.between(entry.getEntryTime(), entry.getExitTime());
        long hours = duration.toHours();
        long minutes = duration.toMinutes() % 60;
        return String.format("%dh %dmin", hours, minutes);
    }

    @Override
    public ParkingEntry getActiveEntryByPlateAndCard(String licensePlate, String cardLast4) {
        Span span = tracer.spanBuilder("ParkingService.getActiveEntryByPlateAndCard").startSpan();
        try {
            span.setAttribute("vehicle.license_plate", licensePlate);
            span.setAttribute("card.last4", cardLast4);
            ParkingEntry entry = parkingEntryRepository.findByLicensePlateAndStatusAndCardLast4(
                    licensePlate,
                    ParkingEntry.EntryStatus.ACTIVE,
                    cardLast4
            ).orElseThrow(() -> new RuntimeException("No active parking session found"));
            span.setAttribute("parking_entry.id", entry.getId());
            return entry;
        } catch (Exception e) {
            span.recordException(e);
            span.setStatus(StatusCode.ERROR, "Error fetching entry by plate and card");
            throw e;
        } finally {
            span.end();
        }
    }
}
