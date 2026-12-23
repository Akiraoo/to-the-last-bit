package me.percydan.borderremover.devtest;

import static me.percydan.borderremover.devtest.Driver.*;

/** 每套測試各自開新世界，互不依賴，可以同時執行。 */
final class Plans {
    private static final long SEED = 20261222L;

    private Plans() {
    }

    static void run(String plan) {
        try {
            String world = "devtest-" + plan + "-" + System.currentTimeMillis();
            switch (plan) {
                case "far31" -> BorderChecks.farPosition(world, SEED, 31_000_000);
                case "far33" -> BorderChecks.farPosition(world, SEED, 33_500_000);
                case "corner31" -> BorderChecks.negativeCorner(world, SEED, 31_000_000);
                case "corner33" -> BorderChecks.negativeCorner(world, SEED, 33_500_000);
                case "far100" -> BorderChecks.farPosition(world, SEED, 99_999_900);
                case "corner100" -> BorderChecks.negativeCorner(world, SEED, 99_999_900);
                case "far250" -> BorderChecks.farPosition(world, SEED, 249_999_900);
                case "corner250" -> BorderChecks.negativeCorner(world, SEED, 249_999_900);
                case "seameast" -> PageChecks.seamEast(world, SEED);
                case "seamcorner" -> PageChecks.seamCorner(world, SEED);
                case "pageborder" -> PageChecks.pageBorder(world, SEED);
                case "alias" -> PageChecks.alias(world, SEED);
                case "rush" -> PageChecks.rush(world, SEED);
                case "recycle" -> PageChecks.recycle(world, SEED);
                case "life0" -> PageChecks.life(world, SEED, 1000);
                case "life100" -> PageChecks.life(world, SEED, 99_999_900);
                case "life250" -> PageChecks.life(world, SEED, 249_999_900);
                case "farx" -> BorderChecks.farPosition(world, SEED, Integer.getInteger("borderremover.devtest.far"));
                case "cornerx" -> BorderChecks.negativeCorner(world, SEED, Integer.getInteger("borderremover.devtest.far"));
                case "lifex" -> PageChecks.life(world, SEED, Integer.getInteger("borderremover.devtest.far"));
                case "walls" -> BorderChecks.walls(world, SEED, Integer.getInteger("borderremover.devtest.far"));
                case "tour" -> TourChecks.run(world, SEED, Integer.getInteger("borderremover.devtest.far"), Integer.getInteger("borderremover.devtest.farz", Integer.getInteger("borderremover.devtest.far")));
                case "voxylimit" -> VoxyLimitChecks.run(world, SEED);
                case "mask" -> VoxyLimitChecks.mask(world, SEED, System.getProperty("borderremover.devtest.holes", "20000,100000000"));
                case "structures" -> StructureChecks.run(world, SEED, Integer.getInteger("borderremover.devtest.far"));
                case "soundx" -> SoundChecks.run(world, SEED, System.getProperty("borderremover.devtest.sounds", "1000,100000000,249999000"));
                case "speed" -> SpeedChecks.run(world, SEED);
                case "same" -> SameChecks.run(world, SEED);
                case "tall" -> TallChecks.run(world, SEED);
                case "shaders" -> ShaderChecks.run(world, SEED);
                case "cross" -> BorderChecks.crossing(world, SEED);
                case "farlands" -> FarLandsChecks.survey(world, SEED);
                case "density" -> FarLandsChecks.density(world, SEED);
                case "observe" -> BorderChecks.observe(world, SEED);
                case "config" -> ConfigChecks.run();
                case "configrestart" -> ConfigChecks.afterRestart();
                case "dash" -> MachChecks.dash(world, SEED);
                case "offset" -> OffsetChecks.run(world, SEED);
                case "limits" -> LimitChecks.run(world, SEED);
                case "leaving" -> LimitChecks.leaving(world, SEED);
                case "multi" -> MultiplayerChecks.run();
                case "refused" -> MultiplayerChecks.refused();
                case "removed" -> BorderChecks.openAfterRemoval();
                case "reinstalled" -> BorderChecks.openAfterReinstall();
                case "upgradecreate" -> UpgradeChecks.create(SEED);
                case "upgradeopen" -> UpgradeChecks.open();
                case "oldcreate" -> BorderChecks.createOldWorlds(SEED);
                case "oldopen" -> BorderChecks.openOldWorlds();
                case "edge" -> BorderChecks.edge(world, SEED);
                default -> throw new IllegalArgumentException("unknown plan " + plan);
            }
            settle();
        } catch (Throwable t) {
            crashed(t);
        }
        writeResults(plan);
        clientRun(MC::stop);
    }
}
