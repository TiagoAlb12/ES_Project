package es.backend.service.impl;

import com.google.genai.Client;
import com.google.genai.types.GenerateContentResponse;
import es.backend.entity.User;
import es.backend.service.AssistantService;
import es.backend.service.ParkingPassService;
import es.backend.service.UserService;
import es.backend.service.VehicleService;
import es.backend.service.ParkingZoneService;
import es.backend.service.PaymentService;
import jakarta.annotation.PostConstruct;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

@Service
public class GeminiAssistantServiceImpl implements AssistantService {

    private final Client geminiClient;

    private String documentationText = "";

    private final UserService userService;
    private final VehicleService vehicleService;
    private final ParkingPassService parkingPassService;
    private final ParkingZoneService parkingZoneService;
    private final PaymentService paymentService;

    public GeminiAssistantServiceImpl(
            @Value("${gemini.api.key}") String apiKey,
            UserService userService,
            VehicleService vehicleService,
            ParkingPassService parkingPassService,
            ParkingZoneService parkingZoneService,
            PaymentService paymentService) {

        this.userService = userService;
        this.vehicleService = vehicleService;
        this.parkingPassService = parkingPassService;
        this.parkingZoneService = parkingZoneService;
        this.paymentService = paymentService;

        this.geminiClient = Client.builder()
                .apiKey(apiKey)
                .build();
    }

    @PostConstruct
    public void loadDocumentation() {
        try {
            var inputStream = getClass().getClassLoader()
                    .getResourceAsStream("data/vpms-dump.txt");

            if (inputStream == null) {
                System.err.println("❌ VPMS dump file NOT FOUND.");
                return;
            }

            BufferedReader reader =
                    new BufferedReader(new InputStreamReader(inputStream, StandardCharsets.UTF_8));

            StringBuilder sb = new StringBuilder();
            String line;

            while ((line = reader.readLine()) != null) {
                sb.append(line).append("\n");
            }

            documentationText = sb.toString();
            System.out.println("✔ VPMS documentation loaded (" + documentationText.length() + " chars)");

        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    @Override
    public String getAssistantReply(String userMessage) {
        try {
            StringBuilder dynamic = new StringBuilder();

            try {
                var zones = parkingZoneService.getAllParkingZones();

                dynamic.append("Parking Zones:\n");
                zones.forEach(z -> dynamic.append("- Zone ID: ").append(z.getId())
                        .append(" | Name: ").append(z.getName())
                        .append(" | Location: ").append(z.getLocation())
                        .append(" | Capacity: ").append(z.getCapacity())
                        .append("\n"));

                dynamic.append("Total number of parking zones: ")
                        .append(zones.size())
                        .append("\n\n");
            } catch (Exception e) {
                dynamic.append("Parking zones data is not available at the moment.\n\n");
            }

            try {
                User user = userService.getAuthUserOrNull();
                if (user == null) {
                    dynamic.append("Real-time data unavailable for this user (not authenticated).\n");
                } else {
                    var vehicles = vehicleService.getVehiclesByUserId(user.getId());
                    var reservations = parkingPassService.getParkingPassesByUser(user.getId());
                    var permanentReservations = parkingPassService.getPermanentReservationsByUser(user.getId());
                    var payments = paymentService.getPaymentsByUserId(user.getId());

                    dynamic.append("User Info:\n")
                            .append("- Name: ").append(user.getName()).append("\n")
                            .append("- Email: ").append(user.getEmail()).append("\n")
                            .append("- Balance: ").append(user.getBalance()).append(" EUR\n\n");

                    dynamic.append("Cars:\n");
                    vehicles.forEach(car -> dynamic.append("- Brand: ").append(car.getMake())
                            .append(" | Model: ").append(car.getModel())
                            .append(" | Plate: ").append(car.getLicensePlate())
                            .append("\n"));

                    dynamic.append("\nReservations:\n");
                    reservations.forEach(r -> dynamic.append("- Reservation #").append(r.getId())
                            .append(" | Start: ").append(r.getValidFrom())
                            .append(" | End: ").append(r.getValidUntil())
                            .append(" | Zone: ").append(r.getZone().getName())
                            .append("\n"));

                    dynamic.append("\nPermanent reservations:\n");
                    permanentReservations.forEach(r -> dynamic.append("- Reservation #").append(r.getId())
                            .append(" | Zone: ").append(r.getZone().getName())
                            .append(" | Space: ").append(
                                    r.getSpace() != null ? r.getSpace().getNumber() : "N/A"
                            )
                            .append(" | Valid From: ").append(r.getValidFrom())
                            .append(" | Valid Until: ").append(r.getValidUntil())
                            .append("\n"));

                    dynamic.append("\nPayments:\n");
                    payments.forEach(p -> dynamic.append("- Payment #").append(p.getId())
                            .append(" | Amount: ").append(p.getAmount()).append(" EUR")
                            .append(" | Zone: ").append(p.getZoneName())
                            .append(" | Date: ").append(p.getTimestamp())
                            .append(" | Method: ").append(p.getPaymentMethod())
                            .append("\n"));

                    dynamic.append("\nSummary:\n");
                    dynamic.append("Number of cars associated with this user: ")
                            .append(vehicles.size()).append("\n");
                    dynamic.append("Number of reservations for this user: ")
                            .append(reservations.size()).append("\n");
                    dynamic.append("Number of permanent reservations for this user: ")
                            .append(permanentReservations.size()).append("\n");
                    dynamic.append("Number of payments for this user: ")
                            .append(payments.size()).append("\n");
                }

            } catch (Exception e) {
                dynamic.append("Real-time data unavailable for this user.\n");
            }

            String prompt = """
                    You are the virtual assistant for VPMS (Vehicle Parking Management System).

                    LANGUAGE & STYLE RULES:
                    - Always answer in English, even if the user writes in Portuguese or any other language.
                    - Be concise, friendly and clear.
                    - Do NOT use Markdown formatting such as **bold**, headings (#) or tables.
                    - Use simple formatting with line breaks and, when useful, numbered or bulleted lists.
                    - When you use real-time user data from the context (cars, reservations, permanent passes, payments, balance, etc.),
                      make that explicit, for example:
                      "According to your account data, you currently have 1 car associated with your account."

                    DATA PRESENTATION RULES:
                    - When listing cars, use this structure:
                      "Cars associated with your account:
                       1) Brand: ...
                          Model: ...
                          Plate: ...
                       2) ..."
                    - When listing reservations, use this structure:
                      "Reservations for your account:
                       1) Reservation ID: ...
                          Zone: ...
                          Start: ...
                          End: ...
                       2) ..."
                    - When listing permanent reservations, mention clearly that they are permanent.
                    - When listing parking zones, use this structure:
                      "Available parking zones:
                       1) Name: ...
                          Location: ...
                          Capacity: ...
                       2) ..."
                    - When talking about payments, use this structure:
                      "Payments for your account:
                       1) Payment ID: ...
                          Amount: ...
                          Date: ...
                          Zone: ...
                       2) ..."
                    - If there are no cars, no reservations, no permanent reservations or no payments,
                      say it clearly, e.g.:
                      "According to your account data, you do not have any payments registered at the moment."

                    KNOWLEDGE RULES:
                    - Use the VPMS documentation and the real-time user data below as your main source of truth.
                    - If the user asks something that is not covered by the documentation or the real-time data,
                      answer exactly:
                      "I do not have information about that in the available VPMS documentation."

                    ====================
                    VPMS Documentation:
                    %s
                    ====================

                    ====================
                    Real-time User Data:
                    %s
                    ====================

                    User message: %s
                    """.formatted(documentationText, dynamic, userMessage);

            GenerateContentResponse response =
                    geminiClient.models.generateContent("gemini-2.5-flash", prompt, null);

            String text = response.text();
            if (text == null || text.isBlank()) {
                return "I could not generate a useful answer at this moment. Please try rephrasing your question.";
            }

            return text;

        } catch (Exception e) {
            e.printStackTrace();
            return "Error contacting the Gemini model. Please check the API key or internet connection.";
        }
    }
}
