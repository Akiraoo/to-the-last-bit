package me.percydan.borderremover.mixin;

import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import java.util.List;
import net.minecraft.core.SectionPos;
import net.minecraft.util.AbortableIterationConsumer;
import net.minecraft.world.level.entity.EntityAccess;
import net.minecraft.world.level.entity.EntitySection;
import net.minecraft.world.level.entity.EntitySectionStorage;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EntitySectionStorage.class)
abstract class EntitySectionStorageMixin<T extends EntityAccess> {
    /** 65,536 格，剛好一區。 */
    @Unique
    private static final int BORDERREMOVER$WIDE = 4096;

    @Shadow
    @Final
    private Long2ObjectMap<EntitySection<T>> sections;

    /**
     * 原版會打包範圍內每一排區段的位置，不管那裡有沒有東西。邊界縮小把玩家拉回幾億格、
     * 或指令用了 {@code @e[distance=..100000000]} 時，一次就會把區號用完。範圍很大時改成只檢查存在的分區。
     */
    @Inject(method = "forEachAccessibleNonEmptySection", at = @At("HEAD"), cancellable = true)
    private void borderremover$skipEmptySpace(AABB box, AbortableIterationConsumer<EntitySection<T>> consumer, CallbackInfo ci) {
        // 外擴的距離和原版相同
        int minX = SectionPos.posToSectionCoord(box.minX - 2);
        int maxX = SectionPos.posToSectionCoord(box.maxX + 2);
        if ((long) maxX - minX < BORDERREMOVER$WIDE) {
            return;
        }
        ci.cancel();
        int minY = SectionPos.posToSectionCoord(box.minY - 4);
        int maxY = SectionPos.posToSectionCoord(box.maxY);
        int minZ = SectionPos.posToSectionCoord(box.minZ - 2);
        int maxZ = SectionPos.posToSectionCoord(box.maxZ + 2);
        for (Long2ObjectMap.Entry<EntitySection<T>> entry : List.copyOf(this.sections.long2ObjectEntrySet())) {
            int x = SectionPos.x(entry.getLongKey());
            int y = SectionPos.y(entry.getLongKey());
            int z = SectionPos.z(entry.getLongKey());
            EntitySection<T> section = entry.getValue();
            if (x >= minX && x <= maxX && y >= minY && y <= maxY && z >= minZ && z <= maxZ
                    && !section.isEmpty() && section.getStatus().isAccessible() && consumer.accept(section).shouldAbort()) {
                return;
            }
        }
    }
}
