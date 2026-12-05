package vn.benmu;

import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

final class NinjaGameTest {
    @TempDir Path folder;

    @Test void projectileAndGrip() throws Exception { IntegrationChecks.orientations(new Content()); }
    @Test void inputAndCombat() throws Exception { IntegrationChecks.motionAndCombat(new Content(),folder); }
    @Test void mapReachabilityAndDuel() throws Exception { IntegrationChecks.duelAndMapRoutes(new Content(),folder); }
    @Test void campaignAndSave() throws Exception { IntegrationChecks.questAndSave(new Content(),folder); }
    @Test void navigation() throws Exception { NavigationChecks.run(new Content(),folder); }
    @Test void dialogueBossesAndPixelUi() throws Exception { PolishChecks.run(new Content(),folder); }
    @Test void nativeFramesAndAudio() throws Exception { IntegrationChecks.render(new Content(),folder); }
}
