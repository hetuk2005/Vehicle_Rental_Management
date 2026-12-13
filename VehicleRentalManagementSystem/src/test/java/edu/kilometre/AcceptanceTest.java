package edu.kilometre;

import edu.kilometre.data.Database;
import edu.kilometre.model.*;
import edu.kilometre.service.*;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.stream.Stream;

/** Standalone regression tests against a real temporary H2 file. No testing library is needed. */
public final class AcceptanceTest {
    private static final LocalDate DAY = LocalDate.of(2027, 3, 8);
    private static int passed;

    private AcceptanceTest() {
    }

    public static void main(String[] args) throws Exception {
        Path dir = Files.createTempDirectory("kilometre-test-");
        try {
            long returned;
            try (Database db = new Database(dir, DAY)) {
                returned = exercise(db, dir);
            }
            try (Database reopened = new Database(dir, DAY.plusDays(50))) {
                RentalService app = on(reopened, DAY.plusDays(50));
                check(rental(app, returned).status() == RentalStatus.RETURNED,
                        "returned record survives a database restart");
                check(app.snapshot().vehicles().size() == 9 && app.snapshot().customers().size() == 4,
                        "restart preserves additions and does not duplicate fixtures");
                check(Receipt.text(rental(app, returned)).contains("Dee Tester"),
                        "historical invoice preserves the original customer name");
            }
            System.out.println(passed + " acceptance checks passed.");
        } finally {
            try (Stream<Path> files = Files.walk(dir)) {
                for (Path file : files.sorted(Comparator.reverseOrder()).toList())
                    Files.deleteIfExists(file);
            }
        }
    }

    private static long exercise(Database db, Path dir) throws Exception {
        RentalService app = on(db, DAY);
        DeskSnapshot start = app.snapshot();
        check(start.vehicles().size() == 7 && start.customers().size() == 3 && start.rentals().size() == 3,
                "documented first-run data");
        Vehicle car = byModel(start, "Maruti Swift"), bike = byModel(start, "Honda Activa"),
                van = byModel(start, "Maruti Eeco");
        check(car instanceof Car && bike instanceof Bike && van instanceof Van
                && car.latePremium().intValueExact() == 500 && bike.latePremium().intValueExact() == 150
                && van.latePremium().intValueExact() == 750, "inheritance and category-specific late premiums");
        check(Pricing.quote(car, DAY).total().compareTo(bd("1800")) == 0
                && Pricing.quote(car, DAY, DAY.plusDays(2)).total().compareTo(bd("3600")) == 0,
                "one-day and date-range quote overloads");
        long customer = app.addCustomer("Dee Tester", "9000000010", "test-dl 42");
        check(app.snapshot().customers().stream()
                .anyMatch(c -> c.id() == customer && c.licence().equals("TESTDL42")),
                "register customer and normalise the licence");
        reject("unique driving licence", () -> app.addCustomer("Another Driver", "9000000011", "TESTDL42"));
        reject("invalid phone number", () -> app.addCustomer("Driver", "123", "UNUSED001"));
        long extra = app.addVehicle("mh 02-qa9001", "Test Van", "Van", bd("1999.95"));
        check(app.snapshot().vehicles().stream().anyMatch(v -> v.id() == extra && v.plate().equals("MH02QA9001")),
                "register vehicle and normalise plate");
        reject("duplicate registration", () -> app.addVehicle("MH02QA9001", "Other", "Van", bd("100")));
        reject("negative daily rate", () -> app.updateVehicle(extra, bd("-1"), false));
        reject("unsupported fractional paise", () -> app.updateVehicle(extra, bd("0.005"), false));
        reject("inverted dates", () -> app.reserve(car.id(), customer, DAY, DAY.minusDays(1)));
        reject("zero-day booking", () -> app.reserve(car.id(), customer, DAY, DAY));
        reject("past pickup date", () -> app.reserve(car.id(), customer, DAY.minusDays(1), DAY.plusDays(1)));
        reject("unknown customer", () -> app.reserve(car.id(), 999999, DAY, DAY.plusDays(1)));
        rejectConflict("service bay blocks booking",
                () -> app.reserve(byModel(start, "Tata Winger").id(), customer, DAY, DAY.plusDays(1)));

        long first = app.reserve(car.id(), customer, DAY, DAY.plusDays(2));
        rejectConflict("overlapping reservation",
                () -> app.reserve(car.id(), customer, DAY.plusDays(1), DAY.plusDays(3)));
        long adjacent = app.reserve(car.id(), customer, DAY.plusDays(2), DAY.plusDays(4));
        check(rental(app, adjacent).start().equals(rental(app, first).due()),
                "back-to-back reservations share a handover date");
        reject("future pickup", () -> app.pickUp(adjacent));
        rejectConflict("service bay protects open reservations",
                () -> app.updateVehicle(car.id(), bd("1850"), true));
        app.updateVehicle(car.id(), bd("2100"), false);
        rejectConflict("stale displayed quote must be reviewed",
                () -> app.reserve(car.id(), customer, DAY.plusDays(8), DAY.plusDays(9), bd("1800")));
        check(rental(app, first).bookedRate().compareTo(bd("1800")) == 0, "rate changes preserve a booked tariff");
        reject("return before pickup", () -> app.returnVehicle(first));
        app.pickUp(first);
        check(rental(app, first).pickedUp().equals(DAY), "record pickup with the desk date");
        reject("cancel a vehicle already on hire", () -> app.cancel(first));
        RentalService handover = on(db, DAY.plusDays(2));
        rejectConflict("previous driver still has the keys", () -> handover.pickUp(adjacent));
        rejectConflict("unreturned hire at or beyond its due date blocks new bookings",
                () -> handover.reserve(car.id(), customer, DAY.plusDays(8), DAY.plusDays(9)));
        RentalService late = on(db, DAY.plusDays(3));
        late.returnVehicle(first);
        Rental closed = rental(late, first);
        Charge bill = Pricing.invoice(closed, closed.returnedOn());
        check(bill.bookedDays() == 2 && bill.lateDays() == 1 && bill.hire().compareTo(bd("3600")) == 0
                && bill.lateHire().compareTo(bd("1800")) == 0 && bill.premium().compareTo(bd("500")) == 0
                && bill.total().compareTo(bd("5900")) == 0, "late invoice itemises hire and the category premium");
        reject("second return", () -> late.returnVehicle(first));
        reject("invoice for open reservation", () -> Receipt.text(rental(late, adjacent)));
        Path invoice = dir.resolve("receipt.txt");
        Receipt.save(invoice, Receipt.text(closed));
        check(Files.readString(invoice, StandardCharsets.UTF_8).contains("₹5,900")
                && Files.readString(invoice).contains(closed.reference()), "UTF-8 text invoice export");
        Receipt.save(invoice, Receipt.text(closed));
        check(Files.readString(invoice).equals(Receipt.text(closed)),
                "repeat invoice export is complete and identical");
        app.updateCustomer(customer, "Updated Driver", "9000000012", "TESTDL42");
        check(app.snapshot().customers().stream()
                .anyMatch(c -> c.id() == customer && c.name().equals("Updated Driver")), "edit customer details");

        late.pickUp(adjacent);
        late.returnVehicle(adjacent);
        Rental early = rental(late, adjacent);
        check(Pricing.invoice(early, early.returnedOn()).total().compareTo(bd("3600")) == 0,
                "early return retains the reserved hire with zero late fee");
        late.updateVehicle(car.id(), bd("2100"), true);
        check(!Availability.canReserve(byModel(late.snapshot(), "Maruti Swift"), late.snapshot().rentals(),
                DAY.plusDays(4), DAY.plusDays(6), late.today()),
                "vehicle can enter service once all rentals close");
        late.updateVehicle(car.id(), bd("2100"), false);
        long cancelled = late.reserve(extra, customer, DAY.plusDays(10), DAY.plusDays(11));
        late.cancel(cancelled);
        check(rental(late, cancelled).status() == RentalStatus.CANCELLED,
                "cancellation is retained in the register");
        check(late.reserve(extra, customer, DAY.plusDays(10), DAY.plusDays(11)) != cancelled,
                "cancellation releases its dates");
        reject("expired reservation pickup",
                () -> on(db, DAY.plusDays(12)).pickUp(late.snapshot().rentals().get(0).id()));

        long raceCar = app.addVehicle("MH02QA9002", "Race Check", "Car", bd("100.25"));
        race(app, raceCar, customer);
        long raceId = app.snapshot().rentals().stream().filter(r -> r.vehicleId() == raceCar).findFirst()
                .orElseThrow().id();
        check(app.snapshot().rentals().stream().filter(r -> r.vehicleId() == raceCar).count() == 1,
                "losing transaction leaves no partial booking");
        app.pickUp(raceId);
        on(db, DAY.plusDays(1)).returnVehicle(raceId);
        Rental exact = rental(app, raceId);
        check(Pricing.invoice(exact, exact.returnedOn()).total().compareTo(bd("100.25")) == 0,
                "on-time return preserves exact paise");
        return first;
    }

    private static void race(RentalService app, long vehicle, long customer) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2), go = new CountDownLatch(1);
        Callable<Boolean> tryReserve = () -> {
            ready.countDown();
            go.await();
            try {
                app.reserve(vehicle, customer, DAY, DAY.plusDays(1));
                return true;
            } catch (BookingConflictException expected) {
                return false;
            }
        };
        try {
            Future<Boolean> a = pool.submit(tryReserve), b = pool.submit(tryReserve);
            if (!ready.await(5, TimeUnit.SECONDS))
                throw new AssertionError("Workers did not start");
            go.countDown();
            check(a.get(12, TimeUnit.SECONDS) ^ b.get(12, TimeUnit.SECONDS),
                    "two concurrent attempts result in exactly one reservation");
        } finally {
            go.countDown();
            pool.shutdownNow();
        }
    }

    private static Vehicle byModel(DeskSnapshot snapshot, String model) {
        return snapshot.vehicles().stream().filter(v -> v.model().equals(model)).findFirst().orElseThrow();
    }

    private static Rental rental(RentalService service, long id) throws RentalException {
        return service.snapshot().rentals().stream().filter(r -> r.id() == id).findFirst().orElseThrow();
    }

    private static BigDecimal bd(String n) {
        return new BigDecimal(n);
    }

    private static RentalService on(Database database, LocalDate day) {
        return new RentalService(database,
                Clock.fixed(day.atStartOfDay(ZoneOffset.UTC).toInstant(), ZoneOffset.UTC));
    }

    @FunctionalInterface
    interface Attempt {
        void run() throws Exception;
    }

    private static void reject(String name, Attempt work) throws Exception {
        try {
            work.run();
        } catch (RentalException ex) {
            check(true, name);
            return;
        }
        throw new AssertionError(name + " should have been rejected.");
    }

    private static void rejectConflict(String name, Attempt work) throws Exception {
        try {
            work.run();
        } catch (BookingConflictException ex) {
            check(true, name);
            return;
        }
        throw new AssertionError(name + " should have been rejected as a conflict.");
    }

    private static void check(boolean test, String name) {
        if (!test)
            throw new AssertionError(name);
        System.out.printf("  %02d  %s%n", ++passed, name);
    }
}

