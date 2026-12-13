package com.example.mekmulti;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

public class ControllerBlockEntity extends BlockEntity {
    private BlockPos center;
    private boolean scanned;

    public ControllerBlockEntity(BlockPos pos, BlockState state) {
        super(MekMultiMod.CONTROLLER_BE.get(), pos, state);
    }

    /** Posição da máquina no centro, ou null se a estrutura não está completa. */
    public BlockPos getCenter() {
        return center;
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, ControllerBlockEntity be) {
        if (!(state.getBlock() instanceof ControllerBlock cb)) return;
        int tier = cb.tier;

        // revalida a estrutura 1x por segundo (escalonado entre controladores)
        boolean time = level.getGameTime() % 20 == Math.floorMod(pos.asLong(), 20L);
        if (!be.scanned || time) {
            be.scanned = true;
            be.center = Structure.findCenter(level, pos, tier);
        }

        if (be.center != null) {
            if (!level.hasChunkAt(be.center)) return;
            BlockEntity machine = level.getBlockEntity(be.center);
            if (machine == null) {
                be.center = null;
                return;
            }
            MekanismBoost.apply(machine, level, Config.speed(tier), Config.parallel(tier), Config.energy(tier));
        }
    }
}
