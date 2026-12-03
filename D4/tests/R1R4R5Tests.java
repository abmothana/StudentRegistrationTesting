import org.junit.jupiter.api.Test;
import registration.DataLoader;
import registration.MeetingTime;
import registration.RegistrationResult;
import registration.RegistrationRules;
import registration.Registry;
import registration.Student;
import registration.Term;

import java.nio.file.Paths;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Automated cases for rules R1 (credit-hour load), R4 (timetable conflicts) and
 * R5 (registration windows). Each method is one case from D3; the method name starts
 * with the D3 case ID. Expected results come from REQUIREMENTS.md and the client
 * answers recorded in D2, not from the behaviour of the code.
 *
 * Run from the project folder with run-tests.bat (Windows) or run-tests.sh.
 */
public class R1R4R5Tests {

    // ---------- helpers ----------

    private static Student student(double gpa, int creditsCompleted) {
        return new Student("T-" + gpa, "Test Student", gpa, creditsCompleted, new LinkedHashMap<>());
    }

    /** True when R1 refuses an add that brings the student's registered hours to 'total'. */
    private static boolean r1Refuses(double gpa, int completed, int total) {
        Student s = student(gpa, completed);
        int added = 3;
        return RegistrationRules.exceedsCreditLimit(total - added, added, RegistrationRules.maxCreditsFor(s));
    }

    private static boolean clash(String existing, String proposed) {
        return RegistrationRules.hasTimeConflict(
                List.of(MeetingTime.parse(existing)), List.of(MeetingTime.parse(proposed)));
    }

    private static Registry freshRegistry() throws Exception {
        Registry registry = DataLoader.load(Paths.get("data"));
        Map<String, String> history = new LinkedHashMap<>();
        history.put("CS1322", "B");
        history.put("IS1310", "B");
        history.put("IS1241", "B");
        history.put("IS1290", "B");
        history.put("IS1337", "B");
        registry.students.put("990001", new Student("990001", "Test Student T1", 3.00, 80, history));
        return registry;
    }

    private static final Term CROSS_YEAR_TERM = new Term("Cross-year test term",
            LocalDate.of(2026, 12, 27), LocalDate.of(2027, 1, 7), LocalDate.of(2027, 4, 15));

    private static RegistrationResult addOn(Registry registry, String date) {
        registry.today = LocalDate.parse(date);
        return registry.register("440104", "IS1476-01");
    }

    private static RegistrationResult dropOn(Registry registry, String registeredOn, String date) {
        registry.today = LocalDate.parse(registeredOn);
        RegistrationResult first = registry.register("440104", "IS1476-01");
        assertTrue(first.success, "setup: the student must be registered before the drop - " + first);
        registry.today = LocalDate.parse(date);
        return registry.drop("440104", "IS1476-01");
    }

    // ---------- R1 credit-hour load ----------

    @Test
    void r1_01() {
        assertFalse(r1Refuses(3.00, 60, 17), "R1-01: GPA 3.00, completed 60, total 17 should be accepted");
    }

    @Test
    void r1_02() {
        assertFalse(r1Refuses(3.00, 60, 18), "R1-02: GPA 3.00, completed 60, total 18 should be accepted");
    }

    @Test
    void r1_03() {
        assertTrue(r1Refuses(3.00, 60, 19), "R1-03: GPA 3.00, completed 60, total 19 should be refused");
    }

    @Test
    void r1_04() {
        assertTrue(r1Refuses(1.99, 60, 13), "R1-04: GPA 1.99, completed 60, total 13 should be refused");
    }

    @Test
    void r1_05() {
        assertFalse(r1Refuses(2.00, 60, 13), "R1-05: GPA 2.00, completed 60, total 13 should be accepted");
    }

    @Test
    void r1_06() {
        assertFalse(r1Refuses(2.01, 60, 13), "R1-06: GPA 2.01, completed 60, total 13 should be accepted");
    }

    @Test
    void r1_07() {
        assertFalse(r1Refuses(1.50, 60, 12), "R1-07: GPA 1.50, completed 60, total 12 should be accepted");
    }

    @Test
    void r1_08() {
        assertTrue(r1Refuses(3.00, 112, 19), "R1-08: GPA 3.00, completed 112, total 19 should be refused");
    }

    @Test
    void r1_09() {
        assertFalse(r1Refuses(3.00, 113, 19), "R1-09: GPA 3.00, completed 113, total 19 should be accepted");
    }

    @Test
    void r1_10() {
        assertFalse(r1Refuses(3.00, 113, 21), "R1-10: GPA 3.00, completed 113, total 21 should be accepted");
    }

    @Test
    void r1_11() {
        assertTrue(r1Refuses(3.00, 113, 22), "R1-11: GPA 3.00, completed 113, total 22 should be refused");
    }

    @Test
    void r1_12() {
        assertFalse(r1Refuses(1.80, 120, 12), "R1-12: GPA 1.80, completed 120, total 12 should be accepted");
    }

    @Test
    void r1_13() {
        assertTrue(r1Refuses(1.80, 120, 13), "R1-13: GPA 1.80, completed 120, total 13 should be refused");
    }

    // ---------- R4 timetable conflicts ----------

    @Test
    void r4_01() {
        assertFalse(clash("SUN 09:00-09:50", "MON 09:00-09:50"), "R4-01: SUN 09:00-09:50 against MON 09:00-09:50 should not clash");
    }

    @Test
    void r4_02() {
        assertFalse(clash("SUN 09:00-09:50", "SUN 09:51-10:40"), "R4-02: SUN 09:00-09:50 against SUN 09:51-10:40 should not clash");
    }

    @Test
    void r4_03() {
        assertFalse(clash("SUN 09:00-09:50", "SUN 09:50-10:40"), "R4-03: SUN 09:00-09:50 against SUN 09:50-10:40 should not clash");
    }

    @Test
    void r4_04() {
        assertTrue(clash("SUN 09:00-09:50", "SUN 09:49-10:40"), "R4-04: SUN 09:00-09:50 against SUN 09:49-10:40 should clash");
    }

    @Test
    void r4_05() {
        assertFalse(clash("SUN 09:00-09:50", "SUN 08:10-09:00"), "R4-05: SUN 09:00-09:50 against SUN 08:10-09:00 should not clash");
    }

    @Test
    void r4_06() {
        assertTrue(clash("SUN 09:00-09:50", "SUN 08:10-09:01"), "R4-06: SUN 09:00-09:50 against SUN 08:10-09:01 should clash");
    }

    @Test
    void r4_07() {
        assertTrue(clash("SUN 09:00-09:50", "SUN 09:00-09:50"), "R4-07: SUN 09:00-09:50 against SUN 09:00-09:50 should clash");
    }

    @Test
    void r4_08() {
        assertTrue(clash("SUN 09:00-09:50", "SUN 09:10-09:40"), "R4-08: SUN 09:00-09:50 against SUN 09:10-09:40 should clash");
    }

    @Test
    void r4_09() {
        assertTrue(clash("SUN 09:00-09:50", "SUN 08:30-10:30"), "R4-09: SUN 09:00-09:50 against SUN 08:30-10:30 should clash");
    }

    @Test
    void r4_10() {
        assertFalse(RegistrationRules.hasTimeConflict(List.of(), List.of(MeetingTime.parse("SUN 09:00-09:50"))),
                "R4-10: an empty schedule cannot clash");
    }

    @Test
    void r4_11() throws Exception {
        Registry registry = freshRegistry();
        assertTrue(registry.register("990001", "IS1382-01").success, "R4-11 setup: IS1382-01 should be accepted");
        RegistrationResult result = registry.register("990001", "IS1341-01");
        assertTrue(result.success, "R4-11: touching sections must not clash - " + result);
    }

    @Test
    void r4_12() throws Exception {
        Registry registry = freshRegistry();
        assertTrue(registry.register("990001", "IS1382-01").success, "R4-12 setup: IS1382-01 should be accepted");
        int seatsBefore = registry.sections.get("IS1330-01").enrolled();
        RegistrationResult result = registry.register("990001", "IS1330-01");
        assertFalse(result.success, "R4-12: a clash on one of three slots must be refused");
        assertTrue("R4-TIME-CONFLICT".equals(result.ruleCode), "R4-12: expected a timetable-conflict rejection - " + result);
        assertEquals(seatsBefore, registry.sections.get("IS1330-01").enrolled(),
                "R4-12: a refused attempt must not take a seat in IS1330-01");
    }

    @Test
    void r4_13() throws Exception {
        Registry registry = freshRegistry();
        assertTrue(registry.register("990001", "IS1480-01").success, "R4-13 setup: IS1480-01 should be accepted");
        int seatsBefore = registry.sections.get("IS1478-02").enrolled();
        RegistrationResult result = registry.register("990001", "IS1478-02");
        assertFalse(result.success, "R4-13: identical slots must be refused");
        assertTrue("R4-TIME-CONFLICT".equals(result.ruleCode), "R4-13: expected a timetable-conflict rejection - " + result);
        assertEquals(seatsBefore, registry.sections.get("IS1478-02").enrolled(),
                "R4-13: a refused attempt must not take a seat in IS1478-02");
    }

    // ---------- R5 registration windows ----------

    @Test
    void r5_01() throws Exception {
        RegistrationResult result = addOn(freshRegistry(), "2026-08-22");
        assertFalse(result.success, "R5-01: add on 2026-08-22 should be refused - " + result);
    }

    @Test
    void r5_02() throws Exception {
        RegistrationResult result = addOn(freshRegistry(), "2026-08-23");
        assertTrue(result.success, "R5-02: add on 2026-08-23 should be accepted - " + result);
    }

    @Test
    void r5_03() throws Exception {
        RegistrationResult result = addOn(freshRegistry(), "2026-08-24");
        assertTrue(result.success, "R5-03: add on 2026-08-24 should be accepted - " + result);
    }

    @Test
    void r5_04() throws Exception {
        RegistrationResult result = addOn(freshRegistry(), "2026-09-02");
        assertTrue(result.success, "R5-04: add on 2026-09-02 should be accepted - " + result);
    }

    @Test
    void r5_05() throws Exception {
        RegistrationResult result = addOn(freshRegistry(), "2026-09-03");
        assertTrue(result.success, "R5-05: add on 2026-09-03 should be accepted - " + result);
    }

    @Test
    void r5_06() throws Exception {
        RegistrationResult result = addOn(freshRegistry(), "2026-09-04");
        assertFalse(result.success, "R5-06: add on 2026-09-04 should be refused - " + result);
    }

    @Test
    void r5_07() throws Exception {
        RegistrationResult result = dropOn(freshRegistry(), "2026-08-30", "2026-08-22");
        assertFalse(result.success, "R5-07: drop on 2026-08-22 should be refused - " + result);
    }

    @Test
    void r5_08() throws Exception {
        Registry registry = freshRegistry();
        int seatsBefore = registry.sections.get("IS1476-01").enrolled();
        RegistrationResult result = dropOn(registry, "2026-08-30", "2026-08-23");
        assertTrue(result.success, "R5-08: drop on 2026-08-23 should be accepted - " + result);
        assertEquals(seatsBefore, registry.sections.get("IS1476-01").enrolled(),
                "R5-08: the dropped seat must return to the section (R3.3)");
    }

    @Test
    void r5_09() throws Exception {
        RegistrationResult result = dropOn(freshRegistry(), "2026-08-30", "2026-08-24");
        assertTrue(result.success, "R5-09: drop on 2026-08-24 should be accepted - " + result);
    }

    @Test
    void r5_10() throws Exception {
        RegistrationResult result = dropOn(freshRegistry(), "2026-08-30", "2026-11-11");
        assertTrue(result.success, "R5-10: drop on 2026-11-11 should be accepted - " + result);
    }

    @Test
    void r5_11() throws Exception {
        RegistrationResult result = dropOn(freshRegistry(), "2026-08-30", "2026-11-12");
        assertTrue(result.success, "R5-11: drop on 2026-11-12 should be accepted - " + result);
    }

    @Test
    void r5_12() throws Exception {
        RegistrationResult result = dropOn(freshRegistry(), "2026-08-30", "2026-11-13");
        assertFalse(result.success, "R5-12: drop on 2026-11-13 should be refused - " + result);
    }

    @Test
    void r5_13() throws Exception {
        Registry registry = freshRegistry();
        registry.term = CROSS_YEAR_TERM;
        RegistrationResult result = dropOn(registry, "2026-12-28", "2026-12-27");
        assertTrue(result.success, "R5-13: cross-year term, drop on 2026-12-27 should be accepted - " + result);
    }

    @Test
    void r5_14() throws Exception {
        Registry registry = freshRegistry();
        registry.term = CROSS_YEAR_TERM;
        RegistrationResult result = dropOn(registry, "2026-12-28", "2027-01-10");
        assertTrue(result.success, "R5-14: cross-year term, drop on 2027-01-10 should be accepted - " + result);
    }

    @Test
    void r5_15() throws Exception {
        Registry registry = freshRegistry();
        registry.term = CROSS_YEAR_TERM;
        RegistrationResult result = dropOn(registry, "2026-12-28", "2027-04-15");
        assertTrue(result.success, "R5-15: cross-year term, drop on 2027-04-15 should be accepted - " + result);
    }

    @Test
    void r5_16() throws Exception {
        Registry registry = freshRegistry();
        registry.term = CROSS_YEAR_TERM;
        RegistrationResult result = dropOn(registry, "2026-12-28", "2027-04-16");
        assertFalse(result.success, "R5-16: cross-year term, drop on 2027-04-16 should be refused - " + result);
    }

    @Test
    void r5_17() throws Exception {
        Registry registry = freshRegistry();
        registry.term = CROSS_YEAR_TERM;
        RegistrationResult result = addOn(registry, "2027-01-07");
        assertTrue(result.success, "R5-17: cross-year term, add on 2027-01-07 should be accepted - " + result);
    }

    @Test
    void r5_18() throws Exception {
        Registry registry = freshRegistry();
        registry.term = CROSS_YEAR_TERM;
        RegistrationResult result = addOn(registry, "2027-01-08");
        assertFalse(result.success, "R5-18: cross-year term, add on 2027-01-08 should be refused - " + result);
    }

    /** R5-19: no expected result (assumption A3 in D2). Records the observed behaviour only. */
    @Test
    void r5_19() throws Exception {
        Registry registry = freshRegistry();
        registry.term = new Term("Inconsistent deadlines", LocalDate.of(2026, 8, 23),
                LocalDate.of(2026, 9, 3), LocalDate.of(2026, 8, 30));
        RegistrationResult result = dropOn(registry, "2026-08-25", "2026-09-01");
        System.out.println("R5-19 observed: " + result);
    }
}
