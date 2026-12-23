package me.percydan.borderremover.devtest;

import static me.percydan.borderremover.devtest.Driver.MC;
import static me.percydan.borderremover.devtest.Driver.check;
import static me.percydan.borderremover.devtest.Driver.client;
import static me.percydan.borderremover.devtest.Driver.clientRun;
import static me.percydan.borderremover.devtest.Driver.command;
import static me.percydan.borderremover.devtest.Driver.createWorld;
import static me.percydan.borderremover.devtest.Driver.fly;
import static me.percydan.borderremover.devtest.Driver.info;
import static me.percydan.borderremover.devtest.Driver.leaveWorld;
import static me.percydan.borderremover.devtest.Driver.look;
import static me.percydan.borderremover.devtest.Driver.player;
import static me.percydan.borderremover.devtest.Driver.screenshot;
import static me.percydan.borderremover.devtest.Driver.server;
import static me.percydan.borderremover.devtest.Driver.serverLevel;
import static me.percydan.borderremover.devtest.Driver.serverPlayer;
import static me.percydan.borderremover.devtest.Driver.sleep;
import static me.percydan.borderremover.devtest.Driver.teleportFlying;
import static me.percydan.borderremover.devtest.Driver.waitFor;

import java.lang.reflect.Method;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Project MACH 的躍遷：走它自己的第三段推進流程，逐刻記錄最遠飛到哪裡。只在模組包的複本裡執行。 */
final class MachChecks {
    /** 放寬後的世界上限。 */
    private static final double HARD_LIMIT = BorderChecks.EDGE + 16;
    private static final boolean SURVIVAL = Boolean.getBoolean("borderremover.devtest.survival");
    private static volatile double clientMax;
    private static volatile double serverMax;
    private static volatile double fastest;

    private MachChecks() {
    }

    /** 每趟的格式是「邊界直徑（0 表示不改）,方向」，從原點出發；方向可以用冒號連成好幾個，表示停下來就接著再跳。 */
    static void dash(String world, long seed) {
        // 比 Project MACH 自己的處理更早執行，才看得到衝過頭的那一刻
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, ClientTickEvent.Post.class, e -> {
            LocalPlayer p = MC.player;
            if (p != null) {
                clientMax = Math.max(clientMax, Math.max(Math.abs(p.getX()), Math.abs(p.getZ())));
                fastest = Math.max(fastest, p.getDeltaMovement().horizontalDistance());
            }
        });
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, ServerTickEvent.Post.class, e ->
                e.getServer().getPlayerList().getPlayers().forEach(p ->
                        serverMax = Math.max(serverMax, Math.max(Math.abs(p.getX()), Math.abs(p.getZ())))));
        int index = 0;
        for (String run : System.getProperty("borderremover.devtest.dashes", "0,-90").split(";")) {
            createWorld(world + "-" + index++, seed);
            if (!run.startsWith("0,")) {
                command("worldborder set " + run.split(",")[0]);
            }
            // 對照組不裝這個模組，只看 Project MACH 和 Voxy 本身
            boolean paged = ModList.get().isLoaded("borderremover");
            Pages.Monitor pages = paged ? new Pages.Monitor() : null;
            info("Voxy ring changes in a new world", VoxyBacklog.report());
            String[] directions = run.split(",")[1].split(":");
            for (int i = 0; i < directions.length; i++) {
                leap(run.split(",")[0] + (directions.length > 1 ? " #" + (i + 1) : "") + " yaw " + directions[i], directions[i], i == 0);
                if (paged) {
                    info("page ids so far", pages.report());
                }
                info("Voxy ring changes not handled yet", VoxyBacklog.report());
                if (Boolean.getBoolean("borderremover.devtest.reload")) {
                    reloadChunks();
                }
            }
            reloadChunks();
            teleportFlying(0.5, 200, 0.5, "");
            sleep(3000);
            if (paged) {
                pages.stopped = true;
                PageChecks.nearOrigin();
            }
            leaveWorld();
        }
    }

    /** 等同按 F3+A。 */
    private static void reloadChunks() {
        clientRun(() -> MC.levelRenderer.allChanged());
        sleep(2000);
        info("Voxy ring changes after reloading the chunks (F3+A)", VoxyBacklog.report());
    }

    private static void leap(String name, String yaw, boolean fromOrigin) {
        double edge = server(() -> serverLevel().getWorldBorder().getMaxX());
        if (fromOrigin) {
            teleportFlying(0.5, 900, 0.5, " " + yaw + " 0");
        } else {
            fly(true);
            look(Float.parseFloat(yaw), 0);
            // 躍遷結束後 Project MACH 會停在原地懸停，要先離開懸停才能再滑翔
            clientRun(MachChecks::leaveHover);
        }
        String from = client(() -> Driver.pos(player().getX(), player().getY(), player().getZ()));
        long start = System.currentTimeMillis();
        command("item replace entity @s armor.chest with projectmach:mach_drive");
        sleep(1500);
        clientMax = serverMax = fastest = 0;
        fly(false);
        if (SURVIVAL) {
            command("gamemode survival");
            // 核心要升滿、燃料加滿、沒有餘熱，生存模式才能躍遷
            for (String setting : new String[] {"mk 6", "all 10", "fuelpct 100", "heat 0"}) {
                command("projectmach set " + setting);
            }
            info(name + " core before", command("projectmach status"));
        }
        clientRun(() -> {
            leaveHover();
            LocalPlayer p = player();
            p.setDeltaMovement(p.getLookAngle().scale(2.5));
            p.startFallFlying();
            p.connection.send(new ServerboundPlayerCommandPacket(p, ServerboundPlayerCommandPacket.Action.START_FALL_FLYING));
            MC.options.keyUp.setDown(true);
        });
        sleep(700);
        info(name + " gliding", client(() -> player().isFallFlying()));
        engage(2);
        sleep(1500);
        engage(3);
        boolean started = waitFor(8000, () -> dashing());
        info(name + " leap started", started);
        boolean ended = waitFor(90_000, () -> !dashing());
        String to = client(() -> Driver.pos(player().getX(), player().getY(), player().getZ()));
        info(name + " route", from + " -> " + to + " in " + (System.currentTimeMillis() - start) / 1000 + " s");
        double stopped = client(() -> Math.max(Math.abs(player().getX()), Math.abs(player().getZ())));
        clientRun(() -> MC.options.keyUp.setDown(false));
        sleep(6000);
        double clientFinal = client(() -> Math.max(Math.abs(player().getX()), Math.abs(player().getZ())));
        double serverFinal = server(() -> Math.max(Math.abs(serverPlayer().getX()), Math.abs(serverPlayer().getZ())));
        String detail = String.format("edge %.0f | stopped at %.0f | furthest client %.1f, server %.1f | final client %.1f, server %.1f | top speed %.0f blocks/tick",
                edge, stopped, clientMax, serverMax, clientFinal, serverFinal, fastest);
        check(name + " leap runs and ends", started && ended, detail);
        if (SURVIVAL) {
            float health = server(() -> serverPlayer().getHealth());
            info(name + " core after", command("projectmach status"));
            check(name + " survives the leap in survival mode", health > 0 && Math.abs(clientFinal - serverFinal) < 1, "health " + health);
            command("gamemode creative");
        }
        // 原版的座標上限就在最大邊界外 15 格
        check(name + " overshoots no more than vanilla", Math.max(clientMax, serverMax) - edge < 15.5, Math.max(clientMax, serverMax) - edge);
        check(name + " never passes the hard limit", clientMax < HARD_LIMIT && serverMax < HARD_LIMIT, HARD_LIMIT - Math.max(clientMax, serverMax));
        screenshot("dash_" + name.replaceAll("[^0-9a-z-]+", "_"));
    }

    private static void engage(int stage) {
        clientRun(() -> {
            try {
                Method enter = Class.forName("dev.local.elytraflightfx.client.DabrBoost")
                        .getDeclaredMethod("enter", int.class, LocalPlayer.class, boolean.class);
                enter.setAccessible(true);
                enter.invoke(null, stage, player(), false);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        });
    }

    private static void leaveHover() {
        try {
            Class.forName("dev.local.elytraflightfx.client.ElytraPhysics").getMethod("clearHover").invoke(null);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static boolean dashing() {
        try {
            return (boolean) Class.forName("dev.local.elytraflightfx.client.BorderDash").getMethod("isActive").invoke(null);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }
}
