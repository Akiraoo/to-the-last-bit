package me.percydan.borderremover.mixin;

import me.percydan.borderremover.PagedCoords;
import net.minecraft.core.SectionPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;

/** 其他打包、還原區段位置的方法，最後都會呼叫這三個。 */
@Mixin(SectionPos.class)
abstract class SectionPosMixin {
    /**
     * @author BorderRemover
     * @reason 改用區號制，見 {@link PagedCoords}。
     */
    @Overwrite
    public static long asLong(int x, int y, int z) {
        return PagedCoords.section(x, y, z);
    }

    /**
     * @author BorderRemover
     * @reason 改用區號制，見 {@link PagedCoords}。
     */
    @Overwrite
    public static int x(long packed) {
        return PagedCoords.sectionX(packed);
    }

    /**
     * @author BorderRemover
     * @reason 改用區號制，見 {@link PagedCoords}。
     */
    @Overwrite
    public static int z(long packed) {
        return PagedCoords.sectionZ(packed);
    }
}
