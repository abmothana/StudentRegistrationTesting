import org.junit.jupiter.api.Test;
import registration.DataLoader;
import registration.Registry;
import registration.Term;
import registration.WebApp;

import java.net.ServerSocket;
import java.net.URI;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Paths;
import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * End-to-end cases that go through the web interface: each test starts the real server
 * (WebApp) and sends the same HTTP requests a browser sends when the student presses Add or
 * Drop. Covers the interface path (E2E), the refusal messages of N1 / QR2, reliability (QR3)
 * and response time (QR4). Expected results come from REQUIREMENTS.md and the client answers
 * in D2: a message must identify the reason in plain language (no exact string is asserted).
 *
 * WebApp has no stop method, so every test starts its own server on a free port and the
 * servers end when the test run ends.
 */
public class InterfaceTests {

    // ---------- helpers ----------

    private static final HttpClient CLIENT = HttpClient.newBuilder()
            .followRedirects(HttpClient.Redirect.NEVER)
            .connectTimeout(Duration.ofSeconds(5))
            .build();

    private static final class Site {
        final Registry registry;
        final int port;
        Site(Registry registry, int port) { this.registry = registry; this.port = port; }
    }

    private static final class Outcome {
        final int code;
        final String status;
        final String message;
        Outcome(int code, String status, String message) {
            this.code = code; this.status = status; this.message = message;
        }
        @Override public String toString() { return code + " " + status + ": " + message; }
    }

    private static Site site() throws Exception {
        Registry registry = DataLoader.load(Paths.get("data"));
        int port;
        try (ServerSocket socket = new ServerSocket(0)) {
            port = socket.getLocalPort();
        }
        new WebApp(registry).start(port);
        return new Site(registry, port);
    }

    private static String enc(String value) {
        return URLEncoder.encode(value == null ? "" : value, StandardCharsets.UTF_8);
    }

    private static Outcome post(Site site, String path, String student, String section) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create("http://localhost:" + site.port + path))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .timeout(Duration.ofSeconds(10))
                .POST(HttpRequest.BodyPublishers.ofString("id=" + enc(student) + "&section=" + enc(section)))
                .build();
        HttpResponse<String> response = CLIENT.send(request, HttpResponse.BodyHandlers.ofString());
        String location = response.headers().firstValue("Location").orElse("");
        Map<String, String> query = new LinkedHashMap<>();
        int mark = location.indexOf('?');
        if (mark >= 0) {
            for (String pair : location.substring(mark + 1).split("&")) {
                int eq = pair.indexOf('=');
                if (eq > 0) {
                    query.put(pair.substring(0, eq),
                            URLDecoder.decode(pair.substring(eq + 1), StandardCharsets.UTF_8));
                }
            }
        }
        return new Outcome(response.statusCode(), query.getOrDefault("status", ""), query.getOrDefault("msg", ""));
    }

    private static Outcome add(Site site, String student, String section) throws Exception {
        return post(site, "/add", student, section);
    }

    private static Outcome drop(Site site, String student, String section) throws Exception {
        return post(site, "/drop", student, section);
    }

    private static String page(Site site, String student) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(
                URI.create("http://localhost:" + site.port + "/student?id=" + enc(student)))
                .timeout(Duration.ofSeconds(10)).GET().build();
        return CLIENT.send(request, HttpResponse.BodyHandlers.ofString()).body();
    }

    /** The text in the Seats column of the Offered sections table, for example "1 of 30". */
    private static String seatsLabel(String html, String sectionId) {
        int from = html.lastIndexOf(sectionId + "</td>");
        Matcher m = Pattern.compile("<td>(\\d+ of \\d+)</td>", Pattern.DOTALL).matcher(html);
        return from >= 0 && m.find(from) ? m.group(1) : "(not found)";
    }

    private static void refusedWithReason(Outcome outcome, String label, String... keywords) {
        assertTrue("error".equals(outcome.status), label + ": the attempt should be refused - " + outcome);
        String text = outcome.message.toLowerCase();
        boolean found = false;
        for (String keyword : keywords) {
            found = found || text.contains(keyword);
        }
        assertTrue(found, label + ": the message must identify the reason in plain language, but the student sees: \""
                + outcome.message + "\"");
    }

    private static void addAll(Site site, String student, String... sections) throws Exception {
        for (String section : sections) {
            Outcome outcome = add(site, student, section);
            assertTrue("ok".equals(outcome.status), "setup: " + section + " should be accepted - " + outcome);
        }
    }

    // ---------- E2E: interface path and defect reproduction ----------

    @Test
    void e2e_01_registerAndDropThroughTheInterface() throws Exception {
        Site s = site();
        Outcome added = add(s, "440104", "IS1476-01");
        assertEquals(303, added.code, "E2E-01: the server answers an add with a redirect");
        assertTrue("ok".equals(added.status), "E2E-01: the add should be accepted - " + added);
        String afterAdd = page(s, "440104");
        assertTrue(afterAdd.contains("Registered credit hours: 3"), "E2E-01: the schedule should show 3 credit hours");
        Outcome dropped = drop(s, "440104", "IS1476-01");
        assertTrue("ok".equals(dropped.status), "E2E-01: the drop should be accepted - " + dropped);
        assertTrue(page(s, "440104").contains("Nothing registered yet."), "E2E-01: the schedule should be empty again");
    }

    @Test
    void e2e_02_exactCreditLimitIsAcceptedThroughTheInterface() throws Exception {
        Site s = site();
        addAll(s, "440102", "IS1476-01", "IS1474-01", "IS1372-01", "IS1478-01", "IS1480-01");
        Outcome sixth = add(s, "440102", "IS1489-01");
        assertTrue("ok".equals(sixth.status), "E2E-02 (R1.1): 18 hours is not more than 18 and should be accepted - " + sixth);
    }

    @Test
    void e2e_03_touchingSectionsAreAcceptedThroughTheInterface() throws Exception {
        Site s = site();
        addAll(s, "440102", "IS1382-01");
        Outcome touching = add(s, "440102", "IS1341-01");
        assertTrue("ok".equals(touching.status), "E2E-03 (R4.2): sections that touch do not clash - " + touching);
    }

    @Test
    void e2e_04_aRefusedAttemptKeepsTheSeatCount() throws Exception {
        Site s = site();
        addAll(s, "440101", "IS1489-01");
        Outcome refused = add(s, "440101", "IS1476-02");
        assertTrue("error".equals(refused.status), "E2E-04 setup: the clash should be refused - " + refused);
        String seats = seatsLabel(page(s, "440104"), "IS1476-02");
        assertTrue("1 of 30".equals(seats), "E2E-04 (R3.3): IS1476-02 should still show 1 of 30 seats available, but shows " + seats);
    }

    @Test
    void e2e_05_dropWorksInATermThatCrossesAYear() throws Exception {
        Site s = site();
        s.registry.term = new Term("Cross-year test term", LocalDate.of(2026, 12, 27),
                LocalDate.of(2027, 1, 7), LocalDate.of(2027, 4, 15));
        s.registry.today = LocalDate.of(2027, 1, 2);
        addAll(s, "440104", "IS1476-01");
        Outcome dropped = drop(s, "440104", "IS1476-01");
        assertTrue("ok".equals(dropped.status), "E2E-05 (R5.2): 2027-01-02 is inside the drop period - " + dropped);
    }

    // ---------- N1 / QR2: every refusal must say why ----------

    @Test
    void n1_01_creditLimitRefusalSaysWhy() throws Exception {
        Site s = site();
        // 440103 is on academic warning (limit 12): 9 hours registered, then a 4-hour course makes 13.
        addAll(s, "440103", "IS1476-01", "IS1478-01", "IS1480-01");
        refusedWithReason(add(s, "440103", "IS1220-01"), "N1-01 (R1)", "credit", "hours", "limit");
    }

    @Test
    void n1_02_prerequisiteRefusalSaysWhy() throws Exception {
        Site s = site();
        refusedWithReason(add(s, "440104", "IS1474-01"), "N1-02 (R2)", "prerequisite");
    }

    @Test
    void n1_03_fullSectionRefusalSaysWhy() throws Exception {
        Site s = site();
        addAll(s, "440104", "IS1476-02");
        refusedWithReason(add(s, "440102", "IS1476-02"), "N1-03 (R3)", "full", "no seats", "capacity");
    }

    @Test
    void n1_04_timetableClashRefusalSaysWhy() throws Exception {
        Site s = site();
        addAll(s, "440101", "IS1489-01");
        refusedWithReason(add(s, "440101", "IS1476-02"), "N1-04 (R4)", "clash", "conflict", "overlap");
    }

    @Test
    void n1_05_addWindowRefusalSaysWhy() throws Exception {
        Site s = site();
        s.registry.today = LocalDate.of(2026, 9, 4);
        refusedWithReason(add(s, "440104", "IS1476-01"), "N1-05 (R5 add)", "add period", "closed", "deadline");
    }

    @Test
    void n1_06_dropWindowRefusalSaysWhy() throws Exception {
        Site s = site();
        addAll(s, "440104", "IS1476-01");
        s.registry.today = LocalDate.of(2026, 11, 13);
        refusedWithReason(drop(s, "440104", "IS1476-01"), "N1-06 (R5 drop)", "drop period", "closed", "deadline");
    }

    @Test
    void n1_07_repeatRefusalSaysWhy() throws Exception {
        Site s = site();
        refusedWithReason(add(s, "440101", "IS1330-01"), "N1-07 (R6)", "already passed", "repeat");
    }

    @Test
    void n1_08_duplicateRefusalSaysWhy() throws Exception {
        Site s = site();
        addAll(s, "440104", "IS1476-01");
        refusedWithReason(add(s, "440104", "IS1476-01"), "N1-08 (R7)", "already registered");
    }

    // ---------- QR3 reliability ----------

    /** Runs 50 attempts (adds and drops, some with invalid input) and returns the HTTP codes. */
    private static List<Integer> fiftyAttempts(Site s) throws Exception {
        Random random = new Random(42);
        List<String> students = new ArrayList<>(s.registry.students.keySet());
        List<String> sections = new ArrayList<>(s.registry.sections.keySet());
        List<Integer> codes = new ArrayList<>();
        for (int i = 0; i < 50; i++) {
            String student = students.get(random.nextInt(students.size()));
            String section = sections.get(random.nextInt(sections.size()));
            if (i % 9 == 4) student = "999999";
            if (i % 11 == 6) section = "NOPE-01";
            Outcome outcome = random.nextInt(10) < 7 ? add(s, student, section) : drop(s, student, section);
            codes.add(outcome.code);
        }
        return codes;
    }

    @Test
    void qr3_01_fiftyAttemptsEndWithoutAServerError() throws Exception {
        Site s = site();
        for (int code : fiftyAttempts(s)) {
            assertEquals(303, code, "QR3-01: every attempt, valid or not, gets a normal answer");
        }
    }

    @Test
    void qr3_02_seatCountsMatchTheSchedulesAfterFiftyAttempts() throws Exception {
        Site s = site();
        Map<String, Integer> before = new LinkedHashMap<>();
        for (String id : s.registry.sections.keySet()) {
            before.put(id, s.registry.sections.get(id).enrolled());
        }
        fiftyAttempts(s);
        List<String> wrong = new ArrayList<>();
        for (String id : s.registry.sections.keySet()) {
            int registered = 0;
            for (String student : s.registry.students.keySet()) {
                if (s.registry.sectionIdsFor(student).contains(id)) registered++;
            }
            int expected = before.get(id) + registered;
            int actual = s.registry.sections.get(id).enrolled();
            if (expected != actual) wrong.add(id + " (expected " + expected + ", found " + actual + ")");
        }
        assertTrue(wrong.isEmpty(), "QR3-02: seat count differs from the schedules in " + wrong.size()
                + " section(s): " + wrong);
    }

    // ---------- QR4 performance ----------

    private static long millis(Callable<Outcome> attempt) throws Exception {
        long start = System.nanoTime();
        attempt.call();
        return (System.nanoTime() - start) / 1_000_000;
    }

    @Test
    void qr4_01_hundredAttemptsAnswerWithinTwoSeconds() throws Exception {
        Site s = site();
        List<Long> times = new ArrayList<>();
        for (int i = 0; i < 50; i++) {
            times.add(millis(() -> add(s, "440104", "IS1476-01")));
            times.add(millis(() -> drop(s, "440104", "IS1476-01")));
        }
        Collections.sort(times);
        long max = times.get(times.size() - 1);
        long p95 = times.get((int) Math.ceil(times.size() * 0.95) - 1);
        System.out.println("QR4-01: 100 attempts, 95th percentile " + p95 + " ms, maximum " + max + " ms");
        assertTrue(max < 2000, "QR4-01: the slowest of 100 attempts took " + max + " ms");
    }

    @Test
    void qr4_02_twentyConcurrentAttemptsAnswerWithinTwoSeconds() throws Exception {
        Site s = site();
        List<String> students = new ArrayList<>(s.registry.students.keySet());
        List<String> sections = new ArrayList<>(s.registry.sections.keySet());
        ExecutorService pool = Executors.newFixedThreadPool(20);
        List<Future<Long>> results = new ArrayList<>();
        for (int i = 0; i < 20; i++) {
            final String student = students.get(i % students.size());
            final String section = sections.get(i % sections.size());
            results.add(pool.submit(() -> millis(() -> add(s, student, section))));
        }
        long max = 0;
        for (Future<Long> result : results) {
            max = Math.max(max, result.get());
        }
        pool.shutdown();
        System.out.println("QR4-02: 20 concurrent attempts, maximum " + max + " ms");
        assertTrue(max < 2000, "QR4-02: the slowest of 20 concurrent attempts took " + max + " ms");
    }
}
