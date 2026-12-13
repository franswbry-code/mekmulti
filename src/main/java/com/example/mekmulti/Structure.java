package com.example.mekmulti;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Estrutura 3x3x3: a máquina fica no centro. Os 8 cantos e as 12 arestas precisam ser
 * blocos de estrutura do MESMO tier do controlador (o controlador também conta).
 * O centro de cada uma das 6 faces fica livre (ar, cabos, tubos...) para entrada/saída.
 */
final class Structure {
    private Structure() {}

    static int tierOf(BlockState s) {
        Block b = s.getBlock();
        if (b instanceof CasingBlock c) return c.tier;
        if (b instanceof ControllerBlock c) return c.tier;
        return 0;
    }

    /** O controlador pode estar em qualquer uma das 26 posições em volta da máquina. */
    static BlockPos findCenter(Level level, BlockPos controller, int tier) {
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (dx == 0 && dy == 0 && dz == 0) continue;
                    BlockPos c = controller.offset(-dx, -dy, -dz);
                    if (!level.hasChunkAt(c)) continue;
                    if (!MekanismBoost.isRecipeMachine(level.getBlockEntity(c))) continue;
                    if (ringComplete(level, c, tier)) return c;
                }
            }
        }
        return null;
    }

    private static boolean ringComplete(Level level, BlockPos c, int tier) {
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
                for (int dz = -1; dz <= 1; dz++) {
                    int nonZero = (dx != 0 ? 1 : 0) + (dy != 0 ? 1 : 0) + (dz != 0 ? 1 : 0);
                    if (nonZero < 2) continue; // centro (0) e centros de face (1) não contam
                    BlockPos p = c.offset(dx, dy, dz);
                    if (!level.hasChunkAt(p)) return false;
                    if (tierOf(level.getBlockState(p)) != tier) return false;
                }
            }
        }
        return true;
    }
}
