/**
 * Runs every host test in turn (./gradlew :app:testHost): compatibility rules, patchers and input
 * code checked on a computer, with no phone. Add a new test's main() here.
 */
public final class HostTests {
    public static void main(String[] args) throws Exception {
        com.hcode91.pocketrelic.GeneralCompatibilityTest.main(new String[0]);
        com.hcode91.pocketrelic.LegacyOuyaInputTest.main(new String[0]);
        com.hcode91.pocketrelic.AirLoaderDiagnosticsTest.main(new String[0]);
        com.hcode91.pocketrelic.PlatformCrashRulesTest.main(new String[0]);
        com.hcode91.pocketrelic.LegacyServiceStartTest.main(new String[0]);
        com.hcode91.pocketrelic.DeviceIdRuleTest.main(new String[0]);
        com.hcode91.pocketrelic.OuyaGameDataLocalRuleTest.main(new String[0]);
        com.hcode91.pocketrelic.GlUniformCountRuleTest.main(new String[0]);
        com.hcode91.pocketrelic.OuyaAccountAndEngineRulesTest.main(new String[0]);
        com.hcode91.pocketrelic.OuyaStoreOfflineRuleTest.main(new String[0]);
        com.hcode91.pocketrelic.OuyaControllerPlayersRuleTest.main(new String[0]);
        com.hcode91.pocketrelic.TvLayoutRuleTest.main(new String[0]);
        com.hcode91.pocketrelic.TvLandscapeRuleTest.main(new String[0]);
        com.hcode91.pocketrelic.TvScreenSizeRuleTest.main(new String[0]);
        com.hcode91.pocketrelic.LowAddressRuleTest.main(new String[0]);
        com.hcode91.pocketrelic.SurfaceDetachRuleTest.main(new String[0]);
        com.hcode91.pocketrelic.ScaleformGlesRuleTest.main(new String[0]);
        com.hcode91.pocketrelic.JetpackJoyrideOfflineRuleTest.main(new String[0]);
        com.hcode91.pocketrelic.UnityOuyaNdkNameRuleTest.main(new String[0]);
        com.hcode91.pocketrelic.LootNetworkingOfflineRuleTest.main(new String[0]);
        com.hcode91.pocketrelic.OuyaUnityForwardRuleTest.main(new String[0]);
        LootServerTest.main(new String[0]);
        com.hcode91.pocketrelic.InControlOuyaProfileRuleTest.main(new String[0]);
        com.hcode91.pocketrelic.InControlOuyaEverywhereRuleTest.main(new String[0]);
        com.hcode91.pocketrelic.UhidGamepadTest.main(new String[0]);
        VirtualPadStateTest.main(new String[0]);
        MemoryScannerTest.main(new String[0]);
        ObbImportTest.main(new String[0]);
        com.hcode91.pocketrelic.StoreClientTest.main(new String[0]);
        com.hcode91.pocketrelic.TombstoneTextTest.main(new String[0]);
        com.hcode91.pocketrelic.ClickteamSurfaceLayoutRuleTest.main(new String[0]);
        com.hcode91.pocketrelic.JavascriptInterfaceRuleTest.main(new String[0]);
        com.hcode91.pocketrelic.WebViewThreadRuleTest.main(new String[0]);
        com.hcode91.pocketrelic.CallGuardRulesTest.main(new String[0]);
        com.hcode91.pocketrelic.GameMakerPadTest.main(new String[0]);
        com.hcode91.pocketrelic.PrivateLibraryStubsTest.main(new String[0]);
        com.hcode91.pocketrelic.UnityEmbeddedRuntimePromotionTest.main(new String[0]);
        com.hcode91.pocketrelic.SharedCompatibilityRulesTest.main(new String[0]);
        com.hcode91.pocketrelic.NativeRuntimeRepairTest.main(new String[0]);
        com.hcode91.pocketrelic.MarmaladeRuntimeRepairTest.main(new String[0]);
        com.hcode91.pocketrelic.EngineInputTest.main(new String[0]);
        com.hcode91.pocketrelic.ArmLiteralPicRepairTest.main(new String[0]);
        com.hcode91.pocketrelic.ModernApkDoctorTest.main(new String[0]);
        VirtualPadTest.main(new String[0]);
        OuyaPadSinkTest.main(new String[0]);
        MarmaladePadSinkTest.main(new String[0]);
    }
}
