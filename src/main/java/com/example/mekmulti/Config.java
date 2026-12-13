package com.example.mekmulti;

import net.minecraftforge.common.ForgeConfigSpec;

/** Valores por tier (arquivo config/mekmulti-common.toml). */
public final class Config {
    public static final ForgeConfigSpec SPEC;

    private static final double[] SPEED_DEF = {2.0, 3.0, 4.0, 6.0};
    private static final int[] PARALLEL_DEF = {2, 4, 8, 16};
    private static final double[] ENERGY_DEF = {1.0, 1.1, 1.2, 1.3};

    private static final ForgeConfigSpec.DoubleValue[] SPEED = new ForgeConfigSpec.DoubleValue[MekMultiMod.TIERS];
    private static final ForgeConfigSpec.IntValue[] PARALLEL = new ForgeConfigSpec.IntValue[MekMultiMod.TIERS];
    private static final ForgeConfigSpec.DoubleValue[] ENERGY = new ForgeConfigSpec.DoubleValue[MekMultiMod.TIERS];

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        for (int i = 0; i < MekMultiMod.TIERS; i++) {
            b.push("tier" + (i + 1));
            SPEED[i] = b.comment("Multiplicador de velocidade (2.0 = o ciclo dura metade do tempo)")
                .defineInRange("speed", SPEED_DEF[i], 1.0, 100.0);
            PARALLEL[i] = b.comment("Quantos itens a máquina processa por ciclo")
                .defineInRange("itemsPerCycle", PARALLEL_DEF[i], 1, 64);
            ENERGY[i] = b.comment("Multiplicador extra de energia por operação (1.0 = sem extra). "
                    + "O gasto por tick já cresce com itemsPerCycle.")
                .defineInRange("energyFactor", ENERGY_DEF[i], 0.1, 10.0);
            b.pop();
        }
        SPEC = b.build();
    }

    private Config() {}

    public static double speed(int tier) { return SPEED[tier - 1].get(); }
    public static int parallel(int tier) { return PARALLEL[tier - 1].get(); }
    public static double energy(int tier) { return ENERGY[tier - 1].get(); }
}
