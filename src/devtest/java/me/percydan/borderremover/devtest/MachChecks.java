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
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Project MACH 的躍遷：走它自己的第三段推進流程，逐刻記錄最遠飛到哪裡。只在模組包的複本裡執行。 */
final class MachChecks {
    /** BlockPos 能表示的最遠座標。 */
    private static final double HARD_LIMIT = 33_554_432.0;
    private static volatile double clientMax;
    private static volatile double serverMax;
    private static volatile double fastest;

    private MachChecks() {
    }

    /** 每趟的格式是「邊界直徑（0 表示不改）,方向」，都從原點出發。 */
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
            leap(run, run.split(",")[1]);
            leaveWorld();
        }
    }

    private static void leap(String name, String yaw) {
        double edge = server(() -> serverLevel().getWorldBorder().getMaxX());
        teleportFlying(0.5, 900, 0.5, " " + yaw + " 0");
        command("item replace entity @s armor.chest with projectmach:mach_drive");
        sleep(1500);
        clientMax = serverMax = fastest = 0;
        fly(false);
        clientRun(() -> {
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
        boolean ended = waitFor(40_000, () -> !dashing());
        double stopped = client(() -> Math.max(Math.abs(player().getX()), Math.abs(player().getZ())));
        clientRun(() -> MC.options.keyUp.setDown(false));
        sleep(6000);
        double clientFinal = client(() -> Math.max(Math.abs(player().getX()), Math.abs(player().getZ())));
        double serverFinal = server(() -> Math.max(Math.abs(serverPlayer().getX()), Math.abs(serverPlayer().getZ())));
        String detail = String.format("edge %.0f | stopped at %.0f | furthest client %.1f, server %.1f | final client %.1f, server %.1f | top speed %.0f blocks/tick",
                edge, stopped, clientMax, serverMax, clientFinal, serverFinal, fastest);
        check(name + " leap runs and ends", started && ended, detail);
        // 原版的座標上限就在最大邊界外 15 格
        check(name + " overshoots no more than vanilla", Math.max(clientMax, serverMax) - edge < 15.5, Math.max(clientMax, serverMax) - edge);
        check(name + " never passes the hard limit", clientMax < HARD_LIMIT && serverMax < HARD_LIMIT, HARD_LIMIT - Math.max(clientMax, serverMax));
        screenshot("dash_" + name.replace(',', '_'));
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

    private static boolean dashing() {
        try {
            return (boolean) Class.forName("dev.local.elytraflightfx.client.BorderDash").getMethod("isActive").invoke(null);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }
}
