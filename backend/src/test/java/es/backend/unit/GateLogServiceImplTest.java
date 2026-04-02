package es.backend.unit;

import es.backend.entity.GateLog;
import es.backend.enums.ActionType;
import es.backend.enums.GateAction;
import es.backend.repositories.GateLogRepository;
import es.backend.service.impl.GateLogServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class GateLogServiceImplTest {

    private GateLogRepository gateLogRepository;
    private GateLogServiceImpl gateLogService;

    @BeforeEach
    void setup() {
        gateLogRepository = mock(GateLogRepository.class);
        gateLogService = new GateLogServiceImpl(gateLogRepository);
    }

    @Test
    void shouldLogEntryOpen() {
        when(gateLogRepository.save(any(GateLog.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        GateLog result = gateLogService.logEntryOpen(1L, "AA-00-AA", "user1");

        assertThat(result.getGateAction()).isEqualTo(GateAction.OPEN);
        assertThat(result.getActionType()).isEqualTo(ActionType.ENTRY_AUTO);
        assertThat(result.getParkingZoneId()).isEqualTo(1L);
        assertThat(result.getLicensePlate()).isEqualTo("AA-00-AA");
        verify(gateLogRepository).save(any(GateLog.class));
    }

    @Test
    void shouldLogEntryClose() {
        when(gateLogRepository.save(any(GateLog.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        GateLog result = gateLogService.logEntryClose(2L, "BB-11-BB", "user2");

        assertThat(result.getGateAction()).isEqualTo(GateAction.CLOSE);
        assertThat(result.getActionType()).isEqualTo(ActionType.ENTRY_AUTO);
        verify(gateLogRepository).save(any(GateLog.class));
    }

    @Test
    void shouldLogExitOpen() {
        when(gateLogRepository.save(any(GateLog.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        GateLog result = gateLogService.logExitOpen(3L, "CC-22-CC", "user3");

        assertThat(result.getGateAction()).isEqualTo(GateAction.OPEN);
        assertThat(result.getActionType()).isEqualTo(ActionType.EXIT_AUTO);
        verify(gateLogRepository).save(any(GateLog.class));
    }

    @Test
    void shouldLogExitClose() {
        when(gateLogRepository.save(any(GateLog.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        GateLog result = gateLogService.logExitClose(4L, "DD-33-DD", "user4");

        assertThat(result.getGateAction()).isEqualTo(GateAction.CLOSE);
        assertThat(result.getActionType()).isEqualTo(ActionType.EXIT_AUTO);
        verify(gateLogRepository).save(any(GateLog.class));
    }

    @Test
    void shouldLogManualOpen() {
        when(gateLogRepository.save(any(GateLog.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        GateLog result = gateLogService.logManualOpen(5L, "admin", "maintenance");

        assertThat(result.getGateAction()).isEqualTo(GateAction.OPEN);
        assertThat(result.getActionType()).isEqualTo(ActionType.MANUAL);
        assertThat(result.getTriggeredBy()).isEqualTo("admin");
        assertThat(result.getReason()).isEqualTo("maintenance");
        verify(gateLogRepository).save(any(GateLog.class));
    }

    @Test
    void shouldGetGateLogsWithAllFilters() {
        // Mock repository returning one page with one GateLog
        Page<GateLog> mockPage = new PageImpl<>(List.of(GateLog.builder().licensePlate("AA00AA").build()));
        when(gateLogRepository.findAll(any(Specification.class), any(PageRequest.class)))
                .thenReturn(mockPage);

        LocalDateTime start = LocalDateTime.now().minusDays(1);
        LocalDateTime end = LocalDateTime.now();

        Page<GateLog> result = gateLogService.getGateLogs(
                1L,
                ActionType.ENTRY_AUTO,
                start,
                end,
                "AA-00-AA",
                PageRequest.of(0, 10)
        );

        assertThat(result.getTotalElements()).isEqualTo(1);
        verify(gateLogRepository).findAll(any(Specification.class), any(PageRequest.class));
    }

    @Test
    void shouldGetGateLogsWithoutFilters() {
        Page<GateLog> mockPage = new PageImpl<>(List.of());
        when(gateLogRepository.findAll(any(Specification.class), any(PageRequest.class)))
                .thenReturn(mockPage);

        Page<GateLog> result = gateLogService.getGateLogs(
                null, null, null, null, null, PageRequest.of(0, 5)
        );

        assertThat(result).isNotNull();
        verify(gateLogRepository).findAll(any(Specification.class), any(PageRequest.class));
    }

    @Test
    void shouldHandleEmptyLicensePlate() {
        Page<GateLog> mockPage = new PageImpl<>(List.of());
        when(gateLogRepository.findAll(any(Specification.class), any(PageRequest.class)))
                .thenReturn(mockPage);

        gateLogService.getGateLogs(
                1L, ActionType.ENTRY_AUTO,
                LocalDateTime.now().minusHours(5),
                LocalDateTime.now(),
                "  ",
                PageRequest.of(0, 5)
        );

        verify(gateLogRepository).findAll(any(Specification.class), any(PageRequest.class));
    }

    @Test
    void shouldFilterByStartDateOnly() {
        Page<GateLog> mockPage = new PageImpl<>(List.of(GateLog.builder().timestamp(LocalDateTime.now()).build()));
        when(gateLogRepository.findAll(any(Specification.class), any(PageRequest.class)))
                .thenReturn(mockPage);

        Page<GateLog> result = gateLogService.getGateLogs(
                null,
                null,
                LocalDateTime.now().minusDays(1),
                null,
                null,
                PageRequest.of(0, 5)
        );

        assertThat(result).isNotNull();
        assertThat(result.getTotalElements()).isEqualTo(1);
        verify(gateLogRepository).findAll(any(Specification.class), any(PageRequest.class));
    }

    @Test
    void shouldFilterByEndDateOnly() {
        Page<GateLog> mockPage = new PageImpl<>(List.of(GateLog.builder().timestamp(LocalDateTime.now()).build()));
        when(gateLogRepository.findAll(any(Specification.class), any(PageRequest.class)))
                .thenReturn(mockPage);

        Page<GateLog> result = gateLogService.getGateLogs(
                null,
                null,
                null,
                LocalDateTime.now(),
                null,
                PageRequest.of(0, 5)
        );

        assertThat(result).isNotNull();
        verify(gateLogRepository).findAll(any(Specification.class), any(PageRequest.class));
    }

    @Test
    void shouldNormalizeLicensePlateBeforeFiltering() {
        Page<GateLog> mockPage = new PageImpl<>(List.of(GateLog.builder().licensePlate("AA00AA").build()));
        when(gateLogRepository.findAll(any(Specification.class), any(PageRequest.class)))
                .thenReturn(mockPage);

        gateLogService.getGateLogs(
                null,
                null,
                null,
                null,
                "aa-00-aa",
                PageRequest.of(0, 10)
        );

        verify(gateLogRepository).findAll(any(Specification.class), any(PageRequest.class));
    }

    @Test
    void shouldWorkWithAllNullFilters() {
        Page<GateLog> mockPage = new PageImpl<>(List.of());
        when(gateLogRepository.findAll(any(Specification.class), any(PageRequest.class)))
                .thenReturn(mockPage);

        Page<GateLog> result = gateLogService.getGateLogs(
                null,
                null,
                null,
                null,
                null,
                PageRequest.of(0, 5)
        );

        assertThat(result).isNotNull();
        verify(gateLogRepository).findAll(any(Specification.class), any(PageRequest.class));
    }

    @Test
    void shouldFilterByParkingZoneOnly() {
        Page<GateLog> mockPage = new PageImpl<>(List.of(GateLog.builder().parkingZoneId(1L).build()));
        when(gateLogRepository.findAll(any(Specification.class), any(PageRequest.class)))
                .thenReturn(mockPage);

        Page<GateLog> result = gateLogService.getGateLogs(
                1L, null, null, null, null, PageRequest.of(0, 5)
        );

        assertThat(result.getTotalElements()).isEqualTo(1);
        verify(gateLogRepository).findAll(any(Specification.class), any(PageRequest.class));
    }

    @Test
    void shouldFilterByActionTypeOnly() {
        Page<GateLog> mockPage = new PageImpl<>(List.of(GateLog.builder().actionType(ActionType.ENTRY_AUTO).build()));
        when(gateLogRepository.findAll(any(Specification.class), any(PageRequest.class)))
                .thenReturn(mockPage);

        Page<GateLog> result = gateLogService.getGateLogs(
                null, ActionType.ENTRY_AUTO, null, null, null, PageRequest.of(0, 5)
        );

        assertThat(result.getTotalElements()).isEqualTo(1);
        verify(gateLogRepository).findAll(any(Specification.class), any(PageRequest.class));
    }

    @Test
    void shouldIgnoreLicensePlate_WhenNormalizationBecomesEmpty() {
        Page<GateLog> mockPage = new PageImpl<>(List.of());
        when(gateLogRepository.findAll(any(Specification.class), any(PageRequest.class)))
                .thenReturn(mockPage);

        gateLogService.getGateLogs(
                1L, ActionType.ENTRY_AUTO,
                LocalDateTime.now().minusDays(1),
                LocalDateTime.now(),
                "---",
                PageRequest.of(0,10)
        );

        verify(gateLogRepository).findAll(any(Specification.class), any(PageRequest.class));
    }

    @Test
    void shouldFilterByZoneStartEndOnly() {
        Page<GateLog> mockPage = new PageImpl<>(List.of());
        when(gateLogRepository.findAll(any(Specification.class), any(PageRequest.class)))
                .thenReturn(mockPage);

        gateLogService.getGateLogs(
                3L,
                null,
                LocalDateTime.now().minusHours(10),
                LocalDateTime.now(),
                null,
                PageRequest.of(0, 5)
        );

        verify(gateLogRepository).findAll(any(Specification.class), any(PageRequest.class));
    }


    @Test
    void shouldApplyLicensePlateFilter() {
        Page<GateLog> mockPage = new PageImpl<>(List.of());
        when(gateLogRepository.findAll(any(Specification.class), any(PageRequest.class)))
                .thenReturn(mockPage);

        gateLogService.getGateLogs(
                null,
                null,
                null,
                null,
                "aa-11-aa",
                PageRequest.of(0, 10)
        );

        verify(gateLogRepository).findAll(any(Specification.class), any(PageRequest.class));
    }

    @Test
    void shouldSkipBlankLicensePlate() {
        Page<GateLog> mockPage = new PageImpl<>(List.of());
        when(gateLogRepository.findAll(any(Specification.class), any(PageRequest.class)))
                .thenReturn(mockPage);

        gateLogService.getGateLogs(
                null, null, null, null,
                "   ",
                PageRequest.of(0, 5)
        );

        verify(gateLogRepository).findAll(any(Specification.class), any(PageRequest.class));
    }


}
