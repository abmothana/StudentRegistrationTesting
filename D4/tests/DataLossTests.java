import org.junit.jupiter.api.Test;
import registration.DataLoader;
import registration.Registry;

import java.nio.file.Paths;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * DL-01 checks the client's ruling 10: "A crash or lost data always goes in D5, even with no
 * stated requirement." Starting the system is DataLoader.load(data) (see Main); a restart is the
 * same call again. A registration a student has made must still be there afterwards.
 */
public class DataLossTests {

    @Test
    void dl_01_aRegistrationSurvivesARestartOfTheSystem() throws Exception {
        Registry beforeRestart = DataLoader.load(Paths.get("data"));
        assertTrue(beforeRestart.register("440104", "IS1476-01").success,
                "DL-01 precondition: Reem's add of IS1476-01 must be accepted");

        Registry afterRestart = DataLoader.load(Paths.get("data"));
        assertTrue(afterRestart.sectionIdsFor("440104").contains("IS1476-01"),
                "DL-01: after a restart Reem's registration in IS1476-01 has been lost");
    }
}
