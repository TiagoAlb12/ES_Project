package es.backend.unit.entity;

import es.backend.entity.ParkingSpace;
import es.backend.entity.ParkingZone;
import es.backend.enums.ParkingStatus;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ParkingSpaceTest {

    @Test
    void shouldCreateParkingSpaceAndAccessFields() {
        ParkingZone zone = new ParkingZone();
        zone.setId(1L);

        ParkingSpace space = new ParkingSpace();
        space.setId(10L);
        space.setNumber("A1");
        space.setStatus(ParkingStatus.FREE);
        space.setZone(zone);

        assertAll("ParkingSpace basic fields",
                () -> assertEquals(10L, space.getId()),
                () -> assertEquals("A1", space.getNumber()),
                () -> assertEquals(ParkingStatus.FREE, space.getStatus()),
                () -> assertEquals(zone, space.getZone())
        );
    }

    @Test
    void shouldTestBuilderAndToString() {
        ParkingZone zone = new ParkingZone();
        zone.setId(5L);

        ParkingSpace space = ParkingSpace.builder()
                .id(2L)
                .number("B12")
                .status(ParkingStatus.OCCUPIED)
                .zone(zone)
                .build();

        assertAll("Builder and toString",
                () -> assertNotNull(space),
                () -> assertEquals(2L, space.getId()),
                () -> assertEquals("B12", space.getNumber()),
                () -> assertEquals(ParkingStatus.OCCUPIED, space.getStatus()),
                () -> assertEquals(zone, space.getZone())
        );

        String str = space.toString();
        assertTrue(str.contains("B12"));
        assertTrue(str.contains("OCCUPIED"));
        assertTrue(str.contains("zone"), "zone aparece no toString porque Lombok não respeita @JsonIgnore");
    }

    @Test
    void shouldTestEqualsAndHashCode() {
        ParkingSpace s1 = ParkingSpace.builder().id(1L).number("A1").build();
        ParkingSpace s2 = ParkingSpace.builder().id(1L).number("A1").build();
        ParkingSpace s3 = ParkingSpace.builder().id(2L).number("A2").build();

        assertAll("Equals and hashCode",
                () -> assertEquals(s1, s2),
                () -> assertEquals(s1.hashCode(), s2.hashCode()),
                () -> assertNotEquals(s1, s3),
                () -> assertNotEquals(s1.hashCode(), s3.hashCode())
        );
    }

    @Test
    void shouldReturnAvailableStatusCorrectly() {
        ParkingSpace free = ParkingSpace.builder().status(ParkingStatus.FREE).build();
        ParkingSpace occupied = ParkingSpace.builder().status(ParkingStatus.OCCUPIED).build();
        ParkingSpace reserved = ParkingSpace.builder().status(ParkingStatus.RESERVED).build();

        assertAll("Availability logic",
                () -> assertTrue(free.getAvailable(), "FREE spaces should be available"),
                () -> assertFalse(occupied.getAvailable(), "OCCUPIED spaces should not be available"),
                () -> assertFalse(reserved.getAvailable(), "RESERVED spaces should not be available")
        );
    }

    @Test
    void shouldHandleNullStatusGracefully() {
        ParkingSpace unknown = new ParkingSpace();
        unknown.setStatus(null);
        assertFalse(unknown.getAvailable(), "Null status should be treated as unavailable");
    }

    @Test
    void shouldUseAllArgsConstructorCorrectly() {
        ParkingZone zone = new ParkingZone();
        zone.setId(3L);

        ParkingSpace space = new ParkingSpace(99L, "Z9", ParkingStatus.FREE, zone);

        assertAll("AllArgsConstructor test",
                () -> assertEquals(99L, space.getId()),
                () -> assertEquals("Z9", space.getNumber()),
                () -> assertEquals(ParkingStatus.FREE, space.getStatus()),
                () -> assertEquals(zone, space.getZone())
        );
    }
}
