package me.percydan.borderremover;

import net.minecraft.world.level.Level;

/**
 * 每個實體都會加上這個介面，用來取得它所在的世界。
 *
 * <p>不直接用 {@code Entity.level()}，因為它在 Fabric 執行時的名稱從 1.21.9 起換過，同一個檔就不能通用；
 * 背後的欄位則一直沒變。
 */
public interface LevelHolder {
    Level borderremover$level();
}
