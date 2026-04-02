package es.backend.unit.entity;

import es.backend.entity.AccessControl;
import es.backend.entity.User;
import es.backend.entity.Vehicle;
import es.backend.enums.EventType;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

class AccessControlTest {

    @Test
    void shouldCreateAccessControlUsingSettersAndGetters() {
        // Arrange
        Vehicle vehicle = new Vehicle();
        vehicle.setId(1L);

        User validator = new User();
        validator.setId(2L);

        LocalDateTime timestamp = LocalDateTime.of(2025, 10, 21, 14, 30);

        // Act
        AccessControl access = new AccessControl();
        access.setId(10L);
        access.setVehicle(vehicle);
        access.setTimestamp(timestamp);
        access.setEventType(EventType.ENTRY);
        access.setValidatedBy(validator);

        // Assert
        assertAll("AccessControl basic fields",
                () -> assertEquals(10L, access.getId()),
                () -> assertEquals(vehicle, access.getVehicle()),
                () -> assertEquals(timestamp, access.getTimestamp()),
                () -> assertEquals(EventType.ENTRY, access.getEventType()),
                () -> assertEquals(validator, access.getValidatedBy())
        );
    }

    @Test
    void shouldBuildAccessControlUsingBuilder() {
        // Arrange
        Vehicle vehicle = new Vehicle();
        vehicle.setId(1L);

        User validator = new User();
        validator.setId(2L);

        LocalDateTime timestamp = LocalDateTime.of(2025, 10, 21, 14, 30);

        // Act
        AccessControl access = AccessControl.builder()
                .id(5L)
                .vehicle(vehicle)
                .timestamp(timestamp)
                .eventType(EventType.EXIT)
                .validatedBy(validator)
                .build();

        // Assert
        assertAll("AccessControl builder values",
                () -> assertNotNull(access),
                () -> assertEquals(5L, access.getId()),
                () -> assertEquals(EventType.EXIT, access.getEventType()),
                () -> assertEquals(vehicle, access.getVehicle()),
                () -> assertEquals(validator, access.getValidatedBy()),
                () -> assertEquals(timestamp, access.getTimestamp())
        );

        String str = access.toString();
        assertTrue(str.contains("EXIT"), "toString() deve conter o tipo de evento");
        assertTrue(str.contains("id=5"), "toString() deve conter o id");
    }

    @Test
    void shouldCompareEqualityAndHashCode() {
        // Arrange
        AccessControl a1 = AccessControl.builder().id(1L).eventType(EventType.ENTRY).build();
        AccessControl a2 = AccessControl.builder().id(1L).eventType(EventType.ENTRY).build();
        AccessControl a3 = AccessControl.builder().id(2L).eventType(EventType.EXIT).build();

        // Assert
        assertEquals(a1, a2, "Objetos com o mesmo id devem ser iguais");
        assertNotEquals(a1, a3, "Objetos com ids diferentes não devem ser iguais");
        assertEquals(a1.hashCode(), a2.hashCode(), "hashCode deve ser igual para objetos iguais");
        assertNotEquals(a1.hashCode(), a3.hashCode(), "hashCode deve ser diferente para objetos distintos");
    }
}
