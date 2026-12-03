import org.junit.jupiter.api.Test;
import registration.Course;
import registration.DataLoader;
import registration.RegistrationRules;
import registration.Registry;

import java.nio.file.Paths;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Cases that came out of the code review (static testing) and N3, not out of using the screens.
 *
 * SR-01 confirms DEF-09: findCourse is documented as "not case sensitive" but looks the code up
 * as it is given. Nobody can hit this through the web page today, because DataLoader upper-cases
 * every code when it reads the files and the page only sends codes taken from those files. It is
 * a latent defect: it waits for the first caller that passes a lower-case code (a search box,
 * an import, an admin screen).
 */
public class StaticReviewTests {

    private static Map<String, Course> catalogue() {
        Map<String, Course> catalogue = new LinkedHashMap<>();
        catalogue.put("IS1476", new Course("IS1476", "Software Quality and Experience", 3, List.of("IS1241")));
        return catalogue;
    }

    @Test
    void sr_01_findCourseIgnoresLetterCaseAsItsCommentPromises() {
        assertNotNull(RegistrationRules.findCourse(catalogue(), "is1476"),
                "SR-01: the method comment says codes are not case sensitive, so 'is1476' should find IS1476");
    }

    @Test
    void sr_02_findCourseStillWorksWithTheExactCode() {
        assertNotNull(RegistrationRules.findCourse(catalogue(), "IS1476"),
                "SR-02 (control): the exact upper-case code must be found");
    }

    @Test
    void sr_03_loaderStoresEveryCourseCodeInUpperCase() throws Exception {
        Registry registry = DataLoader.load(Paths.get("data"));
        for (String code : registry.courses.keySet()) {
            assertEquals(code.toUpperCase(), code,
                    "SR-03: the loader is what currently hides DEF-09; if it stops upper-casing, the defect becomes visible");
        }
    }

    @Test
    void sr_04_n3_theSystemLoadsAndDecidesWithoutAnyNetworkCall() throws Exception {
        // N3: the data comes from local files and the rules are pure functions.
        // The whole suite runs with the network adapter disabled; this case records the check.
        Registry registry = DataLoader.load(Paths.get("data"));
        assertTrue(registry.register("440104", "IS1476-01").success,
                "SR-04 (N3): a normal registration must complete using only the local data folder");
    }
}
