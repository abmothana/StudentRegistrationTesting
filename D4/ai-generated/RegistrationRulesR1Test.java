package registration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Black-box tests for rule R1 (credit-hour ceiling) of RegistrationRules.
 *
 * R1.1 A student may not register for more than 18 credit hours in a term.
 * R1.2 A student whose cumulative GPA is below 2.00 is on academic warning
 *      and may not register for more than 12 credit hours in a term.
 * R1.3 A graduating student may register for up to 21 credit hours. A student
 *      is graduating when the credits remaining for the degree can be
 *      completed in one further term.
 * R1.4 The degree requires 134 credit hours in total.
 *
 * Test design: equivalence partitioning plus boundary-value analysis on
 * GPA (2.00), credits completed (graduating threshold) and term load
 * (12 / 18 / 21). "May not register for more than N" means N itself is
 * allowed and N + 1 is rejected.
 */
@DisplayName("R1 - credit-hour ceiling")
class RegistrationRulesR1Test {

    // ---- Test data -------------------------------------------------------

    private static final double GOOD_GPA = 3.00;
    private static final int MID_DEGREE_CREDITS = 60;     // 74 remaining: not graduating

    /** 134 - 21 = 113 completed leaves exactly 21 remaining: the last graduating value. */
    private static final int GRADUATING_BOUNDARY_COMPLETED = 113;

    private static Student student(double gpa, int creditsCompleted) {
        return new Student("S-TEST", "Test Student", gpa, creditsCompleted, Map.of());
    }

    private static Student standardStudent() {
        return student(GOOD_GPA, MID_DEGREE_CREDITS);
    }

    // ---- R1.4 ------------------------------------------------------------

    @Nested
    @DisplayName("R1.4 - the degree requires 134 credit hours")
    class DegreeTotal {

        @Test
        @DisplayName("degree total is 134")
        void degreeTotalIs134() {
            assertEquals(134, Student.DEGREE_CREDIT_HOURS);
        }

        @Test
        @DisplayName("remaining credits = 134 - completed")
        void creditsRemainingIsMeasuredFrom134() {
            assertEquals(134, student(GOOD_GPA, 0).creditsRemaining());
            assertEquals(74, student(GOOD_GPA, 60).creditsRemaining());
            assertEquals(21, student(GOOD_GPA, 113).creditsRemaining());
            assertEquals(0, student(GOOD_GPA, 134).creditsRemaining());
        }
    }

    // ---- R1.1 ------------------------------------------------------------

    @Nested
    @DisplayName("R1.1 - standard ceiling of 18 credit hours")
    class StandardCeiling {

        @Test
        @DisplayName("a student in good standing who is not graduating gets 18")
        void standardStudentGets18() {
            assertEquals(18, RegistrationRules.maxCreditsFor(standardStudent()));
        }

        @Test
        @DisplayName("a new student (0 credits completed) gets 18")
        void newStudentGets18() {
            assertEquals(18, RegistrationRules.maxCreditsFor(student(GOOD_GPA, 0)));
        }

        @Test
        @DisplayName("17 credit hours is within the limit")
        void belowLimitAllowed() {
            assertFalse(RegistrationRules.exceedsCreditLimit(14, 3, 18));
        }

        @Test
        @DisplayName("exactly 18 credit hours is allowed (boundary)")
        void exactly18Allowed() {
            assertFalse(RegistrationRules.exceedsCreditLimit(15, 3, 18),
                    "15 + 3 = 18 is not MORE than 18, so it must be allowed");
        }

        @Test
        @DisplayName("exactly 18 credit hours added in one go is allowed (boundary)")
        void exactly18FromEmptyScheduleAllowed() {
            assertFalse(RegistrationRules.exceedsCreditLimit(0, 18, 18));
        }

        @Test
        @DisplayName("19 credit hours exceeds the limit (boundary + 1)")
        void nineteenRejected() {
            assertTrue(RegistrationRules.exceedsCreditLimit(16, 3, 18));
        }

        @Test
        @DisplayName("well over 18 credit hours exceeds the limit")
        void wellOverRejected() {
            assertTrue(RegistrationRules.exceedsCreditLimit(18, 6, 18));
        }

        @Test
        @DisplayName("end to end: standard student registering up to 18 is allowed")
        void endToEndStandardAt18() {
            int max = RegistrationRules.maxCreditsFor(standardStudent());
            assertFalse(RegistrationRules.exceedsCreditLimit(15, 3, max));
        }

        @Test
        @DisplayName("end to end: standard student registering 19 is rejected")
        void endToEndStandardAt19() {
            int max = RegistrationRules.maxCreditsFor(standardStudent());
            assertTrue(RegistrationRules.exceedsCreditLimit(15, 4, max));
        }
    }

    // ---- R1.2 ------------------------------------------------------------

    @Nested
    @DisplayName("R1.2 - academic warning (GPA < 2.00) ceiling of 12 credit hours")
    class AcademicWarning {

        @Test
        @DisplayName("GPA 1.99 is on warning (just below boundary)")
        void gpaJustBelowIsOnWarning() {
            assertTrue(student(1.99, MID_DEGREE_CREDITS).isOnAcademicWarning());
        }

        @Test
        @DisplayName("GPA exactly 2.00 is NOT on warning (boundary)")
        void gpaExactlyTwoIsNotOnWarning() {
            assertFalse(student(2.00, MID_DEGREE_CREDITS).isOnAcademicWarning());
        }

        @Test
        @DisplayName("GPA 2.01 is not on warning (just above boundary)")
        void gpaJustAboveIsNotOnWarning() {
            assertFalse(student(2.01, MID_DEGREE_CREDITS).isOnAcademicWarning());
        }

        @Test
        @DisplayName("GPA 0.00 is on warning (extreme)")
        void gpaZeroIsOnWarning() {
            assertTrue(student(0.00, MID_DEGREE_CREDITS).isOnAcademicWarning());
        }

        @Test
        @DisplayName("a student on warning gets 12")
        void warningStudentGets12() {
            assertEquals(12, RegistrationRules.maxCreditsFor(student(1.99, MID_DEGREE_CREDITS)));
        }

        @Test
        @DisplayName("a student with GPA exactly 2.00 gets 18, not 12")
        void gpaTwoGetsStandard18() {
            assertEquals(18, RegistrationRules.maxCreditsFor(student(2.00, MID_DEGREE_CREDITS)));
        }

        @Test
        @DisplayName("exactly 12 credit hours is allowed on warning (boundary)")
        void exactly12Allowed() {
            assertFalse(RegistrationRules.exceedsCreditLimit(9, 3, 12),
                    "9 + 3 = 12 is not MORE than 12, so it must be allowed");
        }

        @Test
        @DisplayName("13 credit hours is rejected on warning (boundary + 1)")
        void thirteenRejected() {
            assertTrue(RegistrationRules.exceedsCreditLimit(10, 3, 12));
        }

        @Test
        @DisplayName("end to end: student on warning cannot take a normal 15-hour load")
        void endToEndWarningAt15() {
            int max = RegistrationRules.maxCreditsFor(student(1.50, MID_DEGREE_CREDITS));
            assertTrue(RegistrationRules.exceedsCreditLimit(12, 3, max));
        }
    }

    // ---- R1.3 ------------------------------------------------------------

    @Nested
    @DisplayName("R1.3 - graduating ceiling of 21 credit hours")
    class Graduating {

        @Test
        @DisplayName("113 completed (21 remaining) is graduating (boundary)")
        void twentyOneRemainingIsGraduating() {
            assertTrue(student(GOOD_GPA, GRADUATING_BOUNDARY_COMPLETED).isGraduating());
        }

        @Test
        @DisplayName("112 completed (22 remaining) is NOT graduating (boundary - 1)")
        void twentyTwoRemainingIsNotGraduating() {
            assertFalse(student(GOOD_GPA, GRADUATING_BOUNDARY_COMPLETED - 1).isGraduating());
        }

        @Test
        @DisplayName("120 completed (14 remaining) is graduating")
        void fewRemainingIsGraduating() {
            assertTrue(student(GOOD_GPA, 120).isGraduating());
        }

        @Test
        @DisplayName("60 completed (74 remaining) is not graduating")
        void midDegreeIsNotGraduating() {
            assertFalse(student(GOOD_GPA, MID_DEGREE_CREDITS).isGraduating());
        }

        @Test
        @DisplayName("a graduating student in good standing gets 21")
        void graduatingStudentGets21() {
            assertEquals(21, RegistrationRules.maxCreditsFor(
                    student(GOOD_GPA, GRADUATING_BOUNDARY_COMPLETED)));
        }

        @Test
        @DisplayName("a student one credit short of graduating status gets 18")
        void almostGraduatingGets18() {
            assertEquals(18, RegistrationRules.maxCreditsFor(
                    student(GOOD_GPA, GRADUATING_BOUNDARY_COMPLETED - 1)));
        }

        @Test
        @DisplayName("exactly 21 credit hours is allowed when graduating (boundary)")
        void exactly21Allowed() {
            assertFalse(RegistrationRules.exceedsCreditLimit(18, 3, 21),
                    "18 + 3 = 21 is not MORE than 21, so it must be allowed");
        }

        @Test
        @DisplayName("22 credit hours is rejected when graduating (boundary + 1)")
        void twentyTwoRejected() {
            assertTrue(RegistrationRules.exceedsCreditLimit(19, 3, 21));
        }

        @Test
        @DisplayName("end to end: graduating student can register all 21 remaining hours")
        void endToEndGraduatingCanFinish() {
            Student s = student(GOOD_GPA, GRADUATING_BOUNDARY_COMPLETED);
            int max = RegistrationRules.maxCreditsFor(s);
            assertFalse(RegistrationRules.exceedsCreditLimit(0, s.creditsRemaining(), max),
                    "R1.3 says a graduating student can finish in one term");
        }

        @Test
        @DisplayName("ASSUMPTION: a graduating student on academic warning is still capped at 12")
        void warningOverridesGraduating() {
            // The spec does not say which of R1.2 and R1.3 wins when both apply.
            // This test assumes the stricter rule (warning) wins, which is what the
            // code does. Confirm with the requirements owner.
            assertEquals(12, RegistrationRules.maxCreditsFor(
                    student(1.80, GRADUATING_BOUNDARY_COMPLETED)));
        }
    }
}
