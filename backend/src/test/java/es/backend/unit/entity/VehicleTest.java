package es.backend.unit.entity;

import es.backend.entity.User;
import es.backend.entity.Vehicle;
import es.backend.enums.UserRole;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class VehicleTest {

    @Test
    void shouldCreateVehicleAndAccessFields() {
        User owner = User.builder()
                .id(1L)
                .name("Alice")
                .email("alice@mail.com")
                .role(UserRole.REGISTERED)
                .build();

        Vehicle vehicle = new Vehicle();
        vehicle.setId(10L);
        vehicle.setLicensePlate("AA-11-AA");
        vehicle.setMake("Toyota");
        vehicle.setModel("Corolla");
        vehicle.setColor("Blue");
        vehicle.setImages(List.of("img1.png", "img2.png"));
        vehicle.setOwner(owner);

        assertAll("Vehicle fields",
                () -> assertEquals(10L, vehicle.getId()),
                () -> assertEquals("AA-11-AA", vehicle.getLicensePlate()),
                () -> assertEquals("Toyota", vehicle.getMake()),
                () -> assertEquals("Corolla", vehicle.getModel()),
                () -> assertEquals("Blue", vehicle.getColor()),
                () -> assertEquals(2, vehicle.getImages().size()),
                () -> assertEquals(owner, vehicle.getOwner()),
                () -> assertEquals("Alice", vehicle.getOwner().getName())
        );
    }

    @Test
    void shouldBuildVehicleUsingBuilder() {
        User owner = User.builder()
                .id(2L)
                .name("Bob")
                .email("bob@mail.com")
                .role(UserRole.SECURITY)
                .build();

        Vehicle vehicle = Vehicle.builder()
                .id(20L)
                .licensePlate("BB-22-BB")
                .make("Honda")
                .model("Civic")
                .color("Red")
                .images(List.of("front.jpg", "rear.jpg"))
                .owner(owner)
                .build();

        assertAll("Builder",
                () -> assertEquals("BB-22-BB", vehicle.getLicensePlate()),
                () -> assertEquals("Honda", vehicle.getMake()),
                () -> assertEquals("Civic", vehicle.getModel()),
                () -> assertEquals("Red", vehicle.getColor()),
                () -> assertEquals(2, vehicle.getImages().size()),
                () -> assertEquals("front.jpg", vehicle.getImages().get(0)),
                () -> assertEquals(owner, vehicle.getOwner())
        );

        String str = vehicle.toString();
        assertTrue(str.contains("Honda"));
        assertTrue(str.contains("Civic"));
    }

    @Test
    void shouldTestEqualsAndHashCode() {
        Vehicle v1 = Vehicle.builder().id(1L).licensePlate("AA-11-AA").build();
        Vehicle v2 = Vehicle.builder().id(1L).licensePlate("AA-11-AA").build();
        Vehicle v3 = Vehicle.builder().id(2L).licensePlate("BB-22-BB").build();

        assertAll("equals/hashCode",
                () -> assertEquals(v1, v2),
                () -> assertEquals(v1.hashCode(), v2.hashCode()),
                () -> assertNotEquals(v1, v3),
                () -> assertNotEquals(v1.hashCode(), v3.hashCode())
        );

        assertNotEquals(v1, null);
        assertNotEquals(v1, "string");
    }

    @Test
    void shouldHandleNullFieldsGracefully() {
        Vehicle vehicle = Vehicle.builder()
                .id(null)
                .licensePlate(null)
                .make(null)
                .model(null)
                .color(null)
                .images(null)
                .owner(null)
                .build();

        assertDoesNotThrow(vehicle::toString);
        assertNull(vehicle.getOwner());
    }

    @Test
    void shouldAddAndAccessImageList() {
        Vehicle vehicle = new Vehicle();
        vehicle.setImages(new java.util.ArrayList<>());
        vehicle.getImages().add("photo1.jpg");
        vehicle.getImages().add("photo2.jpg");

        assertEquals(2, vehicle.getImages().size());
        assertTrue(vehicle.getImages().contains("photo1.jpg"));
    }

    @Test
    void shouldUseAllArgsConstructor() {
        User user = User.builder().id(3L).name("Carlos").role(UserRole.ADMIN).build();

        Vehicle vehicle = new Vehicle(
                50L,
                "CC-33-CC",
                "Ford",
                "Focus",
                "Black",
                List.of("side.jpg", "back.jpg"),
                user
        );

        assertAll("AllArgsConstructor",
                () -> assertEquals(50L, vehicle.getId()),
                () -> assertEquals("Ford", vehicle.getMake()),
                () -> assertEquals("Focus", vehicle.getModel()),
                () -> assertEquals("Black", vehicle.getColor()),
                () -> assertEquals(user, vehicle.getOwner())
        );
    }

    @Test
    void shouldUseNoArgsConstructorSafely() {
        Vehicle vehicle = new Vehicle();
        assertNull(vehicle.getId());
        assertNull(vehicle.getLicensePlate());
        assertNull(vehicle.getMake());
        assertNull(vehicle.getOwner());
        assertDoesNotThrow(vehicle::toString);
    }
}
