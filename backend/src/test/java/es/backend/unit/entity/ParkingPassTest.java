package es.backend.unit.entity;

import es.backend.entity.ParkingPass;
import es.backend.entity.ParkingZone;
import es.backend.entity.ParkingSpace;
import es.backend.entity.User;
import es.backend.entity.Vehicle;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.*;

class ParkingPassTest {

    @Test
    void shouldCreateParkingPassAndAccessFields() {
        Vehicle vehicle = new Vehicle();
        vehicle.setId(1L);

        User issuedBy = new User();
        issuedBy.setId(2L);

        ParkingZone zone = new ParkingZone();
        zone.setId(3L);

        ParkingSpace space = new ParkingSpace();
        space.setId(4L);

        LocalDateTime from = LocalDateTime.now();
        LocalDateTime until = from.plusDays(7);

        ParkingPass pass = new ParkingPass();
        pass.setId(10L);
        pass.setVehicle(vehicle);
        pass.setIssuedBy(issuedBy);
        pass.setZone(zone);
        pass.setSpace(space);
        pass.setValidFrom(from);
        pass.setValidUntil(until);
        pass.setIsPermanent(true);

        assertAll("ParkingPass basic fields",
                () -> assertEquals(10L, pass.getId()),
                () -> assertEquals(vehicle, pass.getVehicle()),
                () -> assertEquals(issuedBy, pass.getIssuedBy()),
                () -> assertEquals(zone, pass.getZone()),
                () -> assertEquals(space, pass.getSpace()),
                () -> assertEquals(from, pass.getValidFrom()),
                () -> assertEquals(until, pass.getValidUntil()),
                () -> assertTrue(pass.getIsPermanent())
        );
    }

    @Test
    void shouldBuildParkingPassWithDefaultPermanentFalse() {
        Vehicle v = new Vehicle();
        v.setId(5L);

        User u = new User();
        u.setId(6L);

        ParkingZone z = new ParkingZone();
        z.setId(7L);

        LocalDateTime start = LocalDateTime.of(2025, 10, 21, 10, 0);
        LocalDateTime end = start.plusDays(3);

        ParkingPass pass = ParkingPass.builder()
                .id(20L)
                .vehicle(v)
                .issuedBy(u)
                .zone(z)
                .validFrom(start)
                .validUntil(end)
                .build();

        assertAll("ParkingPass builder fields",
                () -> assertNotNull(pass),
                () -> assertEquals(20L, pass.getId()),
                () -> assertEquals(v, pass.getVehicle()),
                () -> assertEquals(u, pass.getIssuedBy()),
                () -> assertEquals(z, pass.getZone()),
                () -> assertEquals(start, pass.getValidFrom()),
                () -> assertEquals(end, pass.getValidUntil()),
                () -> assertFalse(pass.getIsPermanent(), "O valor padrão deve ser false")
        );

        String str = pass.toString();
        assertTrue(str.contains("20"), "toString deve conter o ID");
        assertTrue(str.contains("validFrom"), "toString deve conter o campo validFrom");
    }

    @Test
    void shouldTestEqualsAndHashCode() {
        ParkingPass p1 = ParkingPass.builder().id(1L).build();
        ParkingPass p2 = ParkingPass.builder().id(1L).build();
        ParkingPass p3 = ParkingPass.builder().id(2L).build();

        assertAll("Equals and hashCode",
                () -> assertEquals(p1, p2, "Objetos com o mesmo id devem ser iguais"),
                () -> assertEquals(p1.hashCode(), p2.hashCode(), "hashCode deve ser igual"),
                () -> assertNotEquals(p1, p3, "Objetos com ids diferentes não devem ser iguais"),
                () -> assertNotEquals(p1.hashCode(), p3.hashCode(), "hashCode deve ser diferente")
        );
    }
}
