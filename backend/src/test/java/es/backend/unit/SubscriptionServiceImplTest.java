package es.backend.unit;

import es.backend.entity.*;
import es.backend.enums.ParkingStatus;
import es.backend.enums.SubscriptionPlan;
import es.backend.repositories.ParkingPassRepository;
import es.backend.repositories.SubscriptionRepository;
import es.backend.service.ParkingSpaceService;
import es.backend.service.impl.SubscriptionServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.*;

import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class SubscriptionServiceImplTest {

    @Mock
    private SubscriptionRepository subscriptionRepository;

    @Mock
    private ParkingPassRepository parkingPassRepository;

    @Mock
    private ParkingSpaceService parkingSpaceService;

    @Mock
    private io.opentelemetry.api.trace.Tracer tracer;

    @Mock
    private io.opentelemetry.api.trace.Span span;

    @InjectMocks
    private SubscriptionServiceImpl subscriptionService;

    private User user;
    private Subscription activeSub;

    @BeforeEach
    void setup() {
        MockitoAnnotations.openMocks(this);

        io.opentelemetry.api.trace.SpanBuilder spanBuilder = mock(io.opentelemetry.api.trace.SpanBuilder.class);
        when(tracer.spanBuilder(anyString())).thenReturn(spanBuilder);
        when(spanBuilder.startSpan()).thenReturn(span);

        when(span.setAttribute(anyString(), anyString())).thenReturn(span);
        when(span.setAttribute(anyString(), anyLong())).thenReturn(span);
        when(span.setAttribute(anyString(), anyBoolean())).thenReturn(span);
        when(span.setStatus(any(), anyString())).thenReturn(span);
        when(span.setStatus(any())).thenReturn(span);
        when(span.recordException(any())).thenReturn(span);

        doNothing().when(span).end();

        user = new User();
        user.setId(1L);
        user.setEmail("user@test.com");

        activeSub = new Subscription();
        activeSub.setId(10L);
        activeSub.setUser(user);
        activeSub.setPlan(SubscriptionPlan.BASIC);
        activeSub.setIsActive(true);
        activeSub.setEndDate(LocalDateTime.now().plusDays(5));
    }


    // createSubscription

    @Test
    void createSubscription_ShouldCreateNew_WhenNoneExists() {
        when(subscriptionRepository.findByUser(user)).thenReturn(Optional.empty());
        when(subscriptionRepository.save(any())).thenAnswer(invocation -> {
            Subscription sub = invocation.getArgument(0);
            if (sub.getId() == null) {
                sub.setId(999L);
            }
            return sub;
        });

        Subscription result = subscriptionService.createSubscription(user, SubscriptionPlan.PREMIUM, 30, 49.99);

        assertEquals(SubscriptionPlan.PREMIUM, result.getPlan());
        assertTrue(result.getIsActive());
        verify(subscriptionRepository).save(any(Subscription.class));
    }

    @Test
    void createSubscription_ShouldUpdateExisting_WhenFound() {
        Subscription existing = new Subscription();
        existing.setUser(user);
        existing.setIsActive(true);
        existing.setPlan(SubscriptionPlan.BASIC);
        when(subscriptionRepository.findByUser(user)).thenReturn(Optional.of(existing));
        when(subscriptionRepository.save(any())).thenAnswer(invocation -> {
            Subscription sub = invocation.getArgument(0);
            if (sub.getId() == null) {
                sub.setId(999L);
            }
            return sub;
        });

        Subscription result = subscriptionService.createSubscription(user, SubscriptionPlan.ENTERPRISE, 15, 99.99);

        assertEquals(SubscriptionPlan.ENTERPRISE, result.getPlan());
        assertTrue(result.getIsActive());
        verify(subscriptionRepository).save(existing);
    }

    // getUserSubscription

    @Test
    void getUserSubscription_ShouldReturnFromRepository() {
        when(subscriptionRepository.findByUserId(1L)).thenReturn(Optional.of(activeSub));

        Optional<Subscription> result = subscriptionService.getUserSubscription(1L);

        assertTrue(result.isPresent());
        verify(subscriptionRepository).findByUserId(1L);
    }

    @Test
    void findByUser_ShouldReturnSubscriptionIfExists() {
        when(subscriptionRepository.findByUser(user)).thenReturn(Optional.of(activeSub));

        Optional<Subscription> result = subscriptionService.findByUser(user);

        assertTrue(result.isPresent());
        verify(subscriptionRepository).findByUser(user);
    }

    // hasActiveSubscription

    @Test
    void hasActiveSubscription_ShouldReturnTrue_WhenActiveAndNotExpired() {
        when(subscriptionRepository.findByUserId(1L)).thenReturn(Optional.of(activeSub));

        assertTrue(subscriptionService.hasActiveSubscription(1L));
    }

    @Test
    void hasActiveSubscription_ShouldReturnFalse_WhenExpired() {
        activeSub.setEndDate(LocalDateTime.now().minusDays(1));
        when(subscriptionRepository.findByUserId(1L)).thenReturn(Optional.of(activeSub));

        assertFalse(subscriptionService.hasActiveSubscription(1L));
    }

    // hasPremiumSubscription

    @Test
    void hasPremiumSubscription_ShouldReturnTrue_WhenPremiumActive() {
        activeSub.setPlan(SubscriptionPlan.PREMIUM);
        when(subscriptionRepository.findByUserId(1L)).thenReturn(Optional.of(activeSub));

        assertTrue(subscriptionService.hasPremiumSubscription(1L));
    }

    @Test
    void hasPremiumSubscription_ShouldReturnFalse_WhenBasic() {
        activeSub.setPlan(SubscriptionPlan.BASIC);
        when(subscriptionRepository.findByUserId(1L)).thenReturn(Optional.of(activeSub));

        assertFalse(subscriptionService.hasPremiumSubscription(1L));
    }

    // getExpiredSubscriptions

    @Test
    void getExpiredSubscriptions_ShouldDelegateToRepository() {
        List<Subscription> expired = List.of(new Subscription(), new Subscription());
        when(subscriptionRepository.findExpiredSubscriptions(any())).thenReturn(expired);

        List<Subscription> result = subscriptionService.getExpiredSubscriptions();

        assertEquals(2, result.size());
        verify(subscriptionRepository).findExpiredSubscriptions(any());
    }

    // deactivateSubscription

    @Test
    void deactivateSubscription_ShouldDeactivateAndDeletePasses() {
        ParkingSpace space = new ParkingSpace();
        space.setId(10L);
        space.setStatus(ParkingStatus.OCCUPIED);

        ParkingPass pass = new ParkingPass();
        pass.setSpace(space);
        pass.setIsPermanent(true);
        pass.setIssuedBy(user);

        activeSub.setUser(user);
        when(subscriptionRepository.findById(10L)).thenReturn(Optional.of(activeSub));
        when(parkingPassRepository.findByIssuedByIdAndIsPermanent(1L, true)).thenReturn(List.of(pass));

        subscriptionService.deactivateSubscription(10L);

        verify(subscriptionRepository).save(activeSub);
        verify(parkingSpaceService).updateParkingSpaceStatus(space.getId(), ParkingStatus.FREE);
        verify(parkingPassRepository).delete(pass);
    }

    // deactivateAllSubscriptions

    @Test
    void deactivateAllSubscriptions_ShouldDeactivateAllActiveOnes() {
        Subscription inactive = new Subscription();
        inactive.setIsActive(false);
        inactive.setUser(user);

        when(subscriptionRepository.findAll()).thenReturn(List.of(activeSub, inactive));
        when(parkingPassRepository.findByIssuedByIdAndIsPermanent(anyLong(), eq(true)))
                .thenReturn(List.of());

        subscriptionService.deactivateAllSubscriptions();

        verify(subscriptionRepository, atLeastOnce()).save(activeSub);
        verify(subscriptionRepository, never()).save(inactive);
    }

    @Test
    void deactivateSubscription_ShouldDoNothing_WhenNotFound() {
        when(subscriptionRepository.findById(99L)).thenReturn(Optional.empty());

        subscriptionService.deactivateSubscription(99L);

        verify(subscriptionRepository, never()).save(any());
        verify(parkingPassRepository, never()).delete(any());
    }

    @Test
    void deactivateSubscription_ShouldHandlePassWithoutSpace() {
        ParkingPass pass = new ParkingPass();
        pass.setSpace(null);
        pass.setIsPermanent(true);
        pass.setIssuedBy(user);

        activeSub.setUser(user);
        when(subscriptionRepository.findById(10L)).thenReturn(Optional.of(activeSub));
        when(parkingPassRepository.findByIssuedByIdAndIsPermanent(1L, true))
                .thenReturn(List.of(pass));

        subscriptionService.deactivateSubscription(10L);

        verify(parkingSpaceService, never()).updateParkingSpaceStatus(anyLong(), any());
        verify(parkingPassRepository).delete(pass);
    }

    @Test
    void deactivateAllSubscriptions_ShouldHandlePassWithoutSpace() {
        Subscription sub = new Subscription();
        sub.setUser(user);
        sub.setIsActive(true);

        ParkingPass pass = new ParkingPass();
        pass.setIsPermanent(true);
        pass.setIssuedBy(user);
        pass.setSpace(null);

        when(subscriptionRepository.findAll()).thenReturn(List.of(sub));
        when(parkingPassRepository.findByIssuedByIdAndIsPermanent(1L, true))
                .thenReturn(List.of(pass));

        subscriptionService.deactivateAllSubscriptions();

        verify(parkingSpaceService, never()).updateParkingSpaceStatus(anyLong(), any());
        verify(parkingPassRepository).delete(pass);
    }

    @Test
    void createSubscription_ShouldReactivateCancelled_WhenExistingInactive() {
        Subscription cancelled = new Subscription();
        cancelled.setUser(user);
        cancelled.setIsActive(false);

        when(subscriptionRepository.findByUser(user)).thenReturn(Optional.of(cancelled));
        when(subscriptionRepository.save(any())).thenAnswer(invocation -> {
            Subscription sub = invocation.getArgument(0);
            if (sub.getId() == null) {
                sub.setId(999L);
            }
            return sub;
        });

        Subscription result = subscriptionService.createSubscription(user, SubscriptionPlan.PREMIUM, 10, 19.99);

        assertTrue(result.getIsActive());
        assertEquals(SubscriptionPlan.PREMIUM, result.getPlan());
        verify(subscriptionRepository).save(cancelled);
    }

    @Test
    void hasActiveSubscription_ShouldReturnFalse_WhenNoSubscription() {
        when(subscriptionRepository.findByUserId(1L)).thenReturn(Optional.empty());

        assertFalse(subscriptionService.hasActiveSubscription(1L));
    }

    @Test
    void hasPremiumSubscription_ShouldReturnFalse_WhenNoSubscription() {
        when(subscriptionRepository.findByUserId(1L)).thenReturn(Optional.empty());

        assertFalse(subscriptionService.hasPremiumSubscription(1L));
    }

    @Test
    void hasPremiumSubscription_ShouldReturnTrue_WhenEnterpriseActive() {
        activeSub.setPlan(SubscriptionPlan.ENTERPRISE);
        when(subscriptionRepository.findByUserId(1L)).thenReturn(Optional.of(activeSub));

        assertTrue(subscriptionService.hasPremiumSubscription(1L));
    }

    @Test
    void deactivateSubscription_ShouldHandleNoPermanentPasses() {
        when(subscriptionRepository.findById(10L)).thenReturn(Optional.of(activeSub));
        when(parkingPassRepository.findByIssuedByIdAndIsPermanent(1L, true))
                .thenReturn(List.of()); // no passes

        subscriptionService.deactivateSubscription(10L);

        verify(subscriptionRepository).save(activeSub);
        verify(parkingPassRepository, never()).delete(any());
    }

    @Test
    void deactivateAllSubscriptions_ShouldHandleEmptyList() {
        when(subscriptionRepository.findAll()).thenReturn(List.of());

        subscriptionService.deactivateAllSubscriptions();

        verify(subscriptionRepository, never()).save(any());
        verify(parkingPassRepository, never()).delete(any());
    }
}
