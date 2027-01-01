/*
 * EndlessIDs
 *
 * Copyright (C) 2022-2026 FalsePattern, The MEGA Team
 * All Rights Reserved
 *
 * The above copyright notice, this permission notice and the word "MEGA"
 * shall be included in all copies or substantial portions of the Software.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Lesser General Public License as published by
 * the Free Software Foundation, only version 3 of the License.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU Lesser General Public License for more details.
 *
 * You should have received a copy of the GNU Lesser General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */

package com.falsepattern.endlessids.mixin.mixins.common.blockitem.vanilla;

import com.falsepattern.endlessids.config.GeneralConfig;
import com.falsepattern.endlessids.mixin.helpers.SubChunkBlockHook;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.world.chunk.NibbleArray;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;

@Mixin(ExtendedBlockStorage.class)
public class ExtendedBlockStorageMixin
{
    @Shadow
    private int blockRefCount;
    @Shadow
    private int tickRefCount;

    /**
     * @author Cardinalstar16
     * @reason Id Extension
     * Thermos does this already, so I just moved this into a mixin that is only loaded if thermos
     * is not enabled.
     */
    @Inject(method = "removeInvalidBlocks", at = @At("HEAD"), cancellable = true)
    private void eid$fastRemoveInvalidBlocks(CallbackInfo ci) {
        final SubChunkBlockHook self = (SubChunkBlockHook) (Object) this;
        // Same layout and nesting as eid$getID, without its per-block NibbleArray calls
        final byte[] b1 = self.eid$getB1();
        final NibbleArray b2Low = self.eid$getB2Low();
        final NibbleArray b2High = b2Low != null ? self.eid$getB2High() : null;
        final byte[] b3 = b2High != null ? self.eid$getB3() : null;

        int blocks = 0;
        int ticking = 0;
        int lastId = 0;
        boolean lastNonAir = false;
        boolean lastTicks = false;

        for (int i = 0; i < 4096; i++) {
            final int shift = (i & 1) << 2;
            int id = b1[i] & 0xFF;
            if (b2Low != null) id |= (b2Low.data[i >> 1] >> shift & 0xF) << 8;
            if (b2High != null) id |= (b2High.data[i >> 1] >> shift & 0xF) << 12;
            if (b3 != null) id |= (b3[i] & 0xFF) << 16;
            if (id == 0) continue;
            if (id != lastId) {
                final Block block = Block.getBlockById(id);
                if (block == null && GeneralConfig.removeInvalidBlocks) {
                    self.eid$setID(i & 15, i >> 8, i >> 4 & 15, 0);
                    continue;
                }
                lastId = id;
                lastNonAir = block != Blocks.air;
                // NPEs on an unregistered id when removal is disabled, as the original does
                lastTicks = lastNonAir && block.getTickRandomly();
            }
            if (lastNonAir) blocks++;
            if (lastTicks) ticking++;
        }

        this.blockRefCount = blocks;
        this.tickRefCount = ticking;
        ci.cancel();
    }
}
