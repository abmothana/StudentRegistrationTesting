import org.junit.jupiter.api.Test;
import registration.Course;
import registration.DataLoader;
import registration.MeetingTime;
import registration.RegistrationResult;
import registration.RegistrationRules;
import registration.Registry;
import registration.Section;
import registration.Student;
import registration.Term;
import registration.WebApp;

import java.net.ServerSocket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Paths;
import java.time.Duration;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Automated cases for rules R2 (prerequisites), R3 (section capacity), R6 (repeating a course),
 * R7 (duplicate registration) and the rule order of Section 5.
 *
 * Cases R2-01 to ORD-03 are the 40 cases of the team's D3 for these rules (first drafted with
 * ChatGPT as a standalone runner, then converted to JUnit so that the whole project runs with one
 * command). The cases marked "added" were added after the review: the client ruling on C-, the
 * seed-data reproductions used in D5, and the order between R1 and R2.
 * Expected results come from REQUIREMENTS.md and the client answers in D2, not from the code.
 */
public class R2R3R6R7Tests {

    // ---------- helpers ----------

    private static Student student(String id, Map<String, String> grades) {
        return new Student(id, "Fixture " + id, 3.0, 60, new LinkedHashMap<>(grades));
    }

    private static Course course(String code, int credits, String... prerequisites) {
        return new Course(code, code, credits, List.of(prerequisites));
    }

    private static boolean prerequisitesMet(Map<String, String> grades, String... required) {
        return RegistrationRules.hasSatisfiedPrerequisites(student("S1", grades), course("TARGET", 3, required));
    }

    private static boolean repeatBlocked(String grade) {
        Map<String, String> grades = new LinkedHashMap<>();
        if (grade != null) {
            grades.put("TARGET", grade);
        }
        return RegistrationRules.isRepeatBlocked(student("S1", grades), "TARGET");
    }

    /** A small registry: sections A1 and A2 (course A), B1 (course B), students S1 and S2. */
    private static Registry registry() {
        Registry r = new Registry();
        r.term = new Term("Test term", LocalDate.parse("2026-08-23"), LocalDate.parse("2026-09-03"),
                LocalDate.parse("2026-11-12"));
        r.today = LocalDate.parse("2026-08-30");
        r.students.put("S1", student("S1", Map.of()));
        r.students.put("S2", student("S2", Map.of()));
        r.courses.put("A", course("A", 3));
        r.courses.put("B", course("B", 3));
        r.sections.put("A1", new Section("A1", "A", 3, List.of(MeetingTime.parse("SUN 09:00-10:00")), 0));
        r.sections.put("A2", new Section("A2", "A", 3, List.of(MeetingTime.parse("MON 09:00-10:00")), 0));
        r.sections.put("B1", new Section("B1", "B", 3, List.of(MeetingTime.parse("TUE 09:00-10:00")), 0));
        return r;
    }

    private static void enrolled(Registry r, int taken) {
        r.sections.put("A1", new Section("A1", "A", 3, List.of(MeetingTime.parse("SUN 09:00-10:00")), taken));
    }

    private static void mustSucceed(RegistrationResult result) {
        assertTrue(result.success, "setup step was refused: " + result);
    }

    private static int booked(Registry r, String student) {
        return r.sectionIdsFor(student).size();
    }

    private static int seats(Registry r, String section) {
        return r.sections.get(section).seatsAvailable();
    }

    /** S1 has already taken five 3-credit sections (15 hours); A is worth 4, so A1 would make 19. */
    private static Registry overCreditLimitRegistry() {
        Registry r = registry();
        enrolled(r, 2);
        r.courses.put("A", course("A", 4));
        for (int i = 0; i < 5; i++) {
            String code = "X" + i;
            r.courses.put(code, course(code, 3));
            r.sections.put(code, new Section(code, code, 3,
                    List.of(MeetingTime.parse("MON " + String.format("%02d", 8 + i * 2) + ":00-"
                            + String.format("%02d", 9 + i * 2) + ":00")), 0));
            mustSucceed(r.register("S1", code));
        }
        return r;
    }

    // ---------- R2: prerequisites ----------

    @Test void r2_01_noPrerequisites() { assertTrue(prerequisitesMet(Map.of())); }
    @Test void r2_02_gradeF() { assertFalse(prerequisitesMet(Map.of("P1", "F"), "P1")); }
    @Test void r2_03_gradeD() { assertTrue(prerequisitesMet(Map.of("P1", "D"), "P1")); }
    @Test void r2_04_gradeDPlus() { assertTrue(prerequisitesMet(Map.of("P1", "D+"), "P1")); }
    @Test void r2_05_gradeC() { assertTrue(prerequisitesMet(Map.of("P1", "C"), "P1")); }
    @Test void r2_06_gradeA() { assertTrue(prerequisitesMet(Map.of("P1", "A"), "P1")); }
    @Test void r2_07_notCompleted() { assertFalse(prerequisitesMet(Map.of(), "P1")); }
    @Test void r2_08_bothPassed() { assertTrue(prerequisitesMet(Map.of("P1", "B", "P2", "D"), "P1", "P2")); }
    @Test void r2_09_secondAbsent() { assertFalse(prerequisitesMet(Map.of("P1", "B"), "P1", "P2")); }
    @Test void r2_10_secondFailed() { assertFalse(prerequisitesMet(Map.of("P1", "B", "P2", "F"), "P1", "P2")); }
    @Test void r2_11_firstAbsent() { assertFalse(prerequisitesMet(Map.of("P2", "B"), "P1", "P2")); }
    @Test void r2_12_firstFailed() { assertFalse(prerequisitesMet(Map.of("P1", "F", "P2", "B"), "P1", "P2")); }
    @Test void r2_13_thirdAbsent() {
        assertFalse(prerequisitesMet(Map.of("P1", "B", "P2", "D"), "P1", "P2", "P3"));
    }

    @Test void r2_14_registryRefusesWhenSecondPrerequisiteMissing() {
        Registry r = registry();
        r.courses.put("A", course("A", 3, "P1", "P2"));
        r.students.put("S1", student("S1", Map.of("P1", "B")));
        RegistrationResult result = r.register("S1", "A1");
        assertFalse(result.success, "S1 has not completed P2, so the add must be refused");
        assertEquals(0, booked(r, "S1"));
        assertEquals(3, seats(r, "A1"));
    }

    @Test void r2_15_registryAcceptsWhenAllPrerequisitesPassed() {
        Registry r = registry();
        r.courses.put("A", course("A", 3, "P1", "P2"));
        r.students.put("S1", student("S1", Map.of("P1", "B", "P2", "D")));
        assertTrue(r.register("S1", "A1").success);
        assertEquals(1, booked(r, "S1"));
        assertEquals(2, seats(r, "A1"));
    }

    // added: the same defect with the supplied seed data, as it is reproduced in the interface
    @Test void r2_16_seedStudentMissingSecondPrerequisiteIS1220() throws Exception {
        Registry r = DataLoader.load(Paths.get("data"));
        r.today = LocalDate.parse("2026-08-30");
        // 440105 passed IS1130 (the first prerequisite of IS1220) but has no CS1242 (the second)
        RegistrationResult result = r.register("440105", "IS1220-01");
        assertFalse(result.success, "440105 has not completed CS1242, so IS1220 must be refused");
    }

    // added: three prerequisites, only the first of them passed
    @Test void r2_17_seedStudentMissingTwoPrerequisitesIS1480() throws Exception {
        Registry r = DataLoader.load(Paths.get("data"));
        r.today = LocalDate.parse("2026-08-30");
        // IS1480 needs IS1241, IS1290 and IS1337; 440105 has only IS1241
        RegistrationResult result = r.register("440105", "IS1480-01");
        assertFalse(result.success, "440105 has not completed IS1290 and IS1337, so IS1480 must be refused");
    }

    // ---------- R3: section capacity ----------

    private static String capacityOutcome(int taken) {
        Registry r = registry();
        enrolled(r, taken);
        RegistrationResult result = r.register("S1", "A1");
        return result.success + "; booked=" + booked(r, "S1") + "; seats=" + seats(r, "A1");
    }

    @Test void r3_01_twoSeatsFree() { assertEquals("true; booked=1; seats=1", capacityOutcome(1)); }
    @Test void r3_02_lastSeat() { assertEquals("true; booked=1; seats=0", capacityOutcome(2)); }
    @Test void r3_03_fullSection() { assertEquals("false; booked=0; seats=0", capacityOutcome(3)); }
    @Test void r3_04_emptySection() { assertEquals("true; booked=1; seats=2", capacityOutcome(0)); }

    @Test void r3_05_lastSeatDropAndReuse() {
        Registry r = registry();
        enrolled(r, 2);
        mustSucceed(r.register("S1", "A1"));
        assertFalse(r.register("S2", "A1").success, "the section is full for S2");
        assertTrue(r.drop("S1", "A1").success);
        assertEquals(1, seats(r, "A1"), "R3.3: the seat returns immediately");
        assertTrue(r.register("S2", "A1").success, "S2 can use the freed seat");
        assertEquals(0, seats(r, "A1"));
        assertEquals(0, booked(r, "S1"));
        assertEquals(1, booked(r, "S2"));
    }

    @Test void r3_06_refusedByTimetableKeepsTheSeat() {
        Registry r = registry();
        enrolled(r, 2);
        r.sections.put("B1", new Section("B1", "B", 3, List.of(MeetingTime.parse("SUN 09:30-10:30")), 0));
        mustSucceed(r.register("S1", "B1"));
        assertFalse(r.register("S1", "A1").success, "A1 overlaps B1");
        assertEquals(1, booked(r, "S1"));
        assertEquals(1, seats(r, "A1"), "a refused attempt must not take a seat");
    }

    @Test void r3_07_refusedByCreditLimitKeepsTheSeat() {
        Registry r = overCreditLimitRegistry();
        assertFalse(r.register("S1", "A1").success, "15 + 4 = 19 hours is over the limit of 18");
        assertEquals(5, booked(r, "S1"));
        assertEquals(1, seats(r, "A1"), "a refused attempt must not take a seat");
    }

    /** Through the web interface: Reem takes the last seat of IS1476-02, Abdullah is refused, Reem drops. */
    @Test void r3_08_lastSeatThroughTheInterface() throws Exception {
        Registry r = DataLoader.load(Paths.get("data"));
        int port;
        try (ServerSocket socket = new ServerSocket(0)) {
            port = socket.getLocalPort();
        }
        new WebApp(r).start(port);
        HttpClient client = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NEVER)
                .connectTimeout(Duration.ofSeconds(5)).build();
        String base = "http://localhost:" + port;

        assertEquals("1 of 30", seatsLabel(page(client, base, "440104"), "IS1476-02"), "before any add");
        post(client, base, "/add", "440104", "IS1476-02");
        String afterFirst = page(client, base, "440104");
        assertTrue(scheduleOf(afterFirst).contains("IS1476-02"), "Reem is registered");
        assertEquals("0 of 30", seatsLabel(afterFirst, "IS1476-02"), "the section is now full");

        post(client, base, "/add", "440105", "IS1476-02");
        assertFalse(scheduleOf(page(client, base, "440105")).contains("IS1476-02"),
                "Abdullah is refused because the section is full");

        post(client, base, "/drop", "440104", "IS1476-02");
        String afterDrop = page(client, base, "440104");
        assertFalse(scheduleOf(afterDrop).contains("IS1476-02"), "Reem has dropped it");
        assertEquals("1 of 30", seatsLabel(afterDrop, "IS1476-02"), "the seat returned");

        post(client, base, "/add", "440105", "IS1476-02");
        assertTrue(scheduleOf(page(client, base, "440105")).contains("IS1476-02"), "Abdullah now has the seat");
    }

    private static String page(HttpClient client, String base, String student) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create(base + "/student?id=" + student))
                .timeout(Duration.ofSeconds(10)).GET().build();
        return client.send(request, HttpResponse.BodyHandlers.ofString()).body();
    }

    private static void post(HttpClient client, String base, String path, String student, String section)
            throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create(base + path))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .timeout(Duration.ofSeconds(10))
                .POST(HttpRequest.BodyPublishers.ofString("id=" + student + "&section=" + section)).build();
        client.send(request, HttpResponse.BodyHandlers.ofString());
    }

    private static String scheduleOf(String html) {
        int from = html.indexOf("<h2>My schedule");
        int to = html.indexOf("<h2>Offered sections");
        return html.substring(from, to);
    }

    private static String seatsLabel(String html, String sectionId) {
        int from = html.indexOf("<tr><td>" + sectionId + "</td>", html.indexOf("<h2>Offered sections"));
        int end = html.indexOf("</tr>", from);
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("(\\d+ of \\d+)").matcher(html.substring(from, end));
        return m.find() ? m.group(1) : "(not found)";
    }

    // ---------- R6: repeating a course ----------

    @Test void r6_01_gradeCIsBlocked() { assertTrue(repeatBlocked("C")); }
    @Test void r6_02_gradeCPlusIsBlocked() { assertTrue(repeatBlocked("C+")); }
    @Test void r6_03_gradeDPlusMayRepeat() { assertFalse(repeatBlocked("D+")); }
    @Test void r6_04_gradeDMayRepeat() { assertFalse(repeatBlocked("D")); }
    @Test void r6_05_gradeBPlusIsBlocked() { assertTrue(repeatBlocked("B+")); }
    @Test void r6_06_gradeAMinusIsBlocked() { assertTrue(repeatBlocked("A-")); }
    @Test void r6_07_gradeFMayRepeat() { assertFalse(repeatBlocked("F")); }
    @Test void r6_08_noGradeIsNotBlocked() { assertFalse(repeatBlocked(null)); }

    private static Registry repeatRegistry(String grade) {
        Registry r = registry();
        r.students.put("S1", student("S1", Map.of("A", grade)));
        return r;
    }

    @Test void r6_09_registryRefusesCPlus() {
        Registry r = repeatRegistry("C+");
        assertFalse(r.register("S1", "A1").success, "C+ is better than C, so the repeat must be refused");
        assertEquals(0, booked(r, "S1"));
        assertEquals(3, seats(r, "A1"));
    }

    @Test void r6_10_registryAcceptsDPlus() {
        Registry r = repeatRegistry("D+");
        assertTrue(r.register("S1", "A1").success);
        assertEquals(1, booked(r, "S1"));
        assertEquals(2, seats(r, "A1"));
    }

    @Test void r6_11_registryRefusesC() {
        Registry r = repeatRegistry("C");
        assertFalse(r.register("S1", "A1").success);
        assertEquals(0, booked(r, "S1"));
        assertEquals(3, seats(r, "A1"));
    }

    // added: client ruling in D2 - C- is below C, so it may be repeated
    @Test void r6_12_gradeCMinusMayRepeat() { assertFalse(repeatBlocked("C-")); }

    // added: the same defect as r6_09, with the supplied seed data
    @Test void r6_13_seedStudentWithCPlusCannotRepeatIS1341() throws Exception {
        Registry r = DataLoader.load(Paths.get("data"));
        r.today = LocalDate.parse("2026-08-30");
        // 440101 already holds IS1341:C+
        assertFalse(r.register("440101", "IS1341-01").success, "IS1341 was passed with C+");
    }

    // ---------- R7: duplicate registration ----------

    private static Registry afterFirstAdd() {
        Registry r = registry();
        mustSucceed(r.register("S1", "A1"));
        return r;
    }

    @Test void r7_01_sameSectionTwice() {
        Registry r = afterFirstAdd();
        assertFalse(r.register("S1", "A1").success);
        assertEquals(1, booked(r, "S1"));
        assertEquals(2, seats(r, "A1"));
    }

    @Test void r7_02_twoSectionsOfTheSameCourse() {
        Registry r = afterFirstAdd();
        assertFalse(r.register("S1", "A2").success);
        assertEquals(1, booked(r, "S1"));
        assertEquals(3, seats(r, "A2"));
    }

    @Test void r7_03_differentCourseIsAllowed() {
        Registry r = afterFirstAdd();
        assertTrue(r.register("S1", "B1").success);
        assertEquals(2, booked(r, "S1"));
        assertEquals(2, seats(r, "B1"));
    }

    // ---------- Section 5: the first failing rule in the listed order ends the attempt ----------

    @Test void ord_01_prerequisiteBeforeRepeat() {
        Registry r = registry();
        r.courses.put("A", course("A", 3, "P1"));
        r.students.put("S1", student("S1", Map.of("A", "B")));
        assertEquals("R2-PREREQUISITE", r.register("S1", "A1").ruleCode);
    }

    @Test void ord_02_capacityBeforeRepeat() {
        Registry r = registry();
        enrolled(r, 3);
        r.students.put("S1", student("S1", Map.of("A", "B")));
        assertEquals("R3-CAPACITY", r.register("S1", "A1").ruleCode);
    }

    @Test void ord_03_capacityBeforeDuplicate() {
        Registry r = registry();
        enrolled(r, 2);
        mustSucceed(r.register("S1", "A1"));
        assertEquals("R3-CAPACITY", r.register("S1", "A1").ruleCode);
    }

    // added: R1 is listed first in Section 5, so it must come before R2
    @Test void ord_04_creditLimitBeforePrerequisite() {
        Registry r = overCreditLimitRegistry();
        r.courses.put("A", course("A", 4, "P1"));
        assertEquals("R1-CREDIT-LIMIT", r.register("S1", "A1").ruleCode);
    }
}
