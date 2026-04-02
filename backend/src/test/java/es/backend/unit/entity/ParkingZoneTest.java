package es.backend.unit.entity;

import es.backend.entity.ParkingSpace;
import es.backend.entity.ParkingZone;
import es.backend.enums.ParkingStatus;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ParkingZoneTest {

    @Test
    void shouldCreateParkingZoneAndAccessFields() {
        ParkingZone zone = new ParkingZone();
        zone.setId(1L);
        zone.setName("Zone A");
        zone.setLocation("Main Street");
        zone.setLatitude(40.123);
        zone.setLongitude(-8.456);
        zone.setCapacity(10);
        zone.setHourlyRate(2.5);
        zone.setDailyRate(15.0);
        zone.setOpenTime("08:00");
        zone.setCloseTime("22:00");

        assertAll("ParkingZone basic fields",
                () -> assertEquals(1L, zone.getId()),
                () -> assertEquals("Zone A", zone.getName()),
                () -> assertEquals("Main Street", zone.getLocation()),
                () -> assertEquals(40.123, zone.getLatitude()),
                () -> assertEquals(-8.456, zone.getLongitude()),
                () -> assertEquals(10, zone.getCapacity()),
                () -> assertEquals(2.5, zone.getHourlyRate()),
                () -> assertEquals(15.0, zone.getDailyRate()),
                () -> assertEquals("08:00", zone.getOpenTime()),
                () -> assertEquals("22:00", zone.getCloseTime()),
                () -> assertNotNull(zone.getSpaces()),
                () -> assertTrue(zone.getSpaces().isEmpty())
        );
    }

    @Test
    void shouldGenerateSpacesAccordingToCapacity() {
        ParkingZone zone = ParkingZone.builder()
                .id(2L)
                .name("Zone B")
                .location("Downtown")
                .capacity(5)
                .build();

        zone.generateSpaces();

        List<ParkingSpace> spaces = zone.getSpaces();
        assertAll("Generated spaces",
                () -> assertEquals(5, spaces.size()),
                () -> assertTrue(spaces.stream().allMatch(s -> s.getStatus() == ParkingStatus.FREE)),
                () -> assertTrue(spaces.stream().allMatch(s -> s.getZone() == zone)),
                () -> assertTrue(spaces.get(0).getNumber().startsWith("Space "))
        );
    }

    @Test
    void shouldHandleZeroOrNullCapacityGracefully() {
        // capacity = 0
        ParkingZone zero = ParkingZone.builder()
                .id(10L)
                .name("ZeroCap")
                .location("EmptyLot")
                .capacity(0)
                .build();

        zero.generateSpaces();
        assertTrue(zero.getSpaces().isEmpty(), "Sem capacidade, não deve gerar espaços");

        // capacity = null
        ParkingZone nullCap = ParkingZone.builder()
                .id(11L)
                .name("NullCap")
                .location("NoWhere")
                .capacity(null)
                .build();

        assertDoesNotThrow(nullCap::generateSpaces, "Deve lidar com capacidade null sem lançar erro");
        assertTrue(nullCap.getSpaces().isEmpty(), "Capacidade null -> lista deve continuar vazia");
    }

    @Test
    void shouldUpdateTransientCountsCorrectly() {
        ParkingZone zone = ParkingZone.builder()
                .id(3L)
                .name("Zone C")
                .location("Airport")
                .capacity(3)
                .build();

        zone.generateSpaces();
        zone.getSpaces().get(0).setStatus(ParkingStatus.OCCUPIED);

        zone.updateTransientCounts();

        assertAll("Transient counts",
                () -> assertEquals(3, zone.getTotalSpaces()),
                () -> assertEquals(2, zone.getAvailableSpaces())
        );
    }

    @Test
    void shouldUpdateTransientCountsWhenNoSpaces() {
        ParkingZone emptyZone = ParkingZone.builder()
                .id(4L)
                .name("Empty")
                .location("Desert")
                .capacity(0)
                .build();

        emptyZone.updateTransientCounts();

        assertEquals(0, emptyZone.getTotalSpaces());
        assertEquals(0, emptyZone.getAvailableSpaces());
    }

    @Test
    void shouldTestBuilderAndToString() {
        ParkingZone zone = ParkingZone.builder()
                .id(5L)
                .name("Zone D")
                .location("Mall")
                .capacity(8)
                .latitude(41.1)
                .longitude(-9.9)
                .openTime("07:00")
                .closeTime("21:00")
                .build();

        assertAll("Builder and toString",
                () -> assertNotNull(zone),
                () -> assertEquals("Zone D", zone.getName()),
                () -> assertEquals("Mall", zone.getLocation()),
                () -> assertEquals(8, zone.getCapacity())
        );

        String str = zone.toString();
        assertTrue(str.contains("Zone D"));
        assertTrue(str.contains("Mall"));
    }

    @Test
    void shouldTestEqualsAndHashCode() {
        ParkingZone z1 = ParkingZone.builder().id(1L).name("Z1").build();
        ParkingZone z2 = ParkingZone.builder().id(1L).name("Z1").build();
        ParkingZone z3 = ParkingZone.builder().id(2L).name("Z2").build();

        assertAll("Equals and hashCode",
                () -> assertEquals(z1, z2),
                () -> assertEquals(z1.hashCode(), z2.hashCode()),
                () -> assertNotEquals(z1, z3),
                () -> assertNotEquals(z1.hashCode(), z3.hashCode())
        );
    }

    @Test
    void shouldUseAllArgsConstructorCorrectly() {
        ParkingZone zone = new ParkingZone(
                99L,
                "Zone X",
                "Harbor",
                40.5,
                -8.7,
                4,
                1.5,
                10.0,
                "06:00",
                "20:00",
                List.of(),
                0L,
                0L
        );

        assertAll("AllArgsConstructor",
                () -> assertEquals(99L, zone.getId()),
                () -> assertEquals("Zone X", zone.getName()),
                () -> assertEquals("Harbor", zone.getLocation()),
                () -> assertEquals(4, zone.getCapacity()),
                () -> assertEquals(1.5, zone.getHourlyRate()),
                () -> assertEquals(10.0, zone.getDailyRate())
        );
    }
}
