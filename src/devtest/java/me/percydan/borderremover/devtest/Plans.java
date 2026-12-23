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
                case "cross" -> BorderChecks.crossing(world, SEED);
                case "farlands" -> FarLandsChecks.survey(world, SEED);
                case "density" -> FarLandsChecks.density(world, SEED);
                case "observe" -> BorderChecks.observe(world, SEED);
                case "config" -> ConfigChecks.run();
                case "configrestart" -> ConfigChecks.afterRestart();
                case "dash" -> MachChecks.dash(world, SEED);
                case "offset" -> OffsetChecks.run(world, SEED);
                case "limits" -> LimitChecks.run(world, SEED);
                case "multi" -> MultiplayerChecks.run();
                case "removed" -> BorderChecks.openAfterRemoval();
                case "reinstalled" -> BorderChecks.openAfterReinstall();
                case "oldcreate" -> BorderChecks.createOldWorlds(SEED);
                case "oldopen" -> BorderChecks.openOldWorlds();
                case "edge" -> BorderChecks.edge(world, SEED);
                default -> throw new IllegalArgumentException("unknown plan " + plan);
            }
        } catch (Throwable t) {
            crashed(t);
        }
        writeResults(plan);
        clientRun(MC::stop);
    }
}
