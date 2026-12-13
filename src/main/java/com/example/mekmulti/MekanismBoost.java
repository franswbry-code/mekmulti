package com.example.mekmulti;

import com.mojang.logging.LogUtils;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.slf4j.Logger;

import java.lang.reflect.Field;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.function.IntSupplier;

/**
 * Acelera a receita em cache de uma máquina do Mekanism (qualquer TileEntityRecipeMachine).
 *
 * Usa reflexão para não precisar do Mekanism na hora de compilar. Os nomes usados abaixo foram
 * conferidos no Mekanism 1.20.1-10.4.16.80 (classes do próprio Mekanism não são ofuscadas).
 *
 * Três "ganchos" são trocados dentro do CachedRecipe:
 *   requiredTicks         -> ciclo mais curto (velocidade)
 *   baselineMaxOperations -> mais itens por ciclo
 *   perTickEnergy         -> fator extra de energia
 * Cada gancho embrulha o original e só age enquanto o controlador renova a "licença" (10 ticks).
 * Se a estrutura quebra ou o controlador some, o efeito acaba sozinho.
 */
final class MekanismBoost {
    private static final Logger LOG = LogUtils.getLogger();

    private static boolean errorLogged;
    private static boolean initDone;
    private static boolean ok;
    private static Class<?> recipeMachine;
    private static Field monitorField;
    private static Method getCachedRecipe;
    private static Field fTicks;
    private static Field fOps;
    private static Field fEnergy;
    private static Method flMultiply;
    private static Method flCreate;
    private static Class<?> flSupplier;

    private MekanismBoost() {}

    private static synchronized boolean init() {
        if (initDone) return ok;
        initDone = true;
        try {
            recipeMachine = Class.forName("mekanism.common.tile.prefab.TileEntityRecipeMachine");
            monitorField = recipeMachine.getDeclaredField("recipeCacheLookupMonitor");
            monitorField.setAccessible(true);

            Class<?> holder = Class.forName("mekanism.api.recipes.cache.ICachedRecipeHolder");
            getCachedRecipe = holder.getMethod("getCachedRecipe", int.class);

            Class<?> cached = Class.forName("mekanism.api.recipes.cache.CachedRecipe");
            fTicks = cached.getDeclaredField("requiredTicks");
            fOps = cached.getDeclaredField("baselineMaxOperations");
            fEnergy = cached.getDeclaredField("perTickEnergy");
            fTicks.setAccessible(true);
            fOps.setAccessible(true);
            fEnergy.setAccessible(true);

            Class<?> fl = Class.forName("mekanism.api.math.FloatingLong");
            flMultiply = fl.getMethod("multiply", fl);
            flCreate = fl.getMethod("create", double.class);
            flSupplier = Class.forName("mekanism.api.math.FloatingLongSupplier");
            ok = true;
        } catch (Throwable t) {
            LOG.error("[mekmulti] Não foi possível se ligar ao Mekanism (versão incompatível?). "
                + "As estruturas não vão ter efeito.", t);
        }
        return ok;
    }

    static boolean isRecipeMachine(BlockEntity be) {
        return be != null && init() && recipeMachine.isInstance(be);
    }

    /** Estado compartilhado pelos três ganchos de uma mesma receita. */
    private static final class State {
        Level level;
        long expiry = Long.MIN_VALUE;
        double speed = 1.0;
        int parallel = 1;
        double energy = 1.0;

        boolean active() {
            return level != null && level.getGameTime() <= expiry;
        }
    }

    private static final class Ticks implements IntSupplier {
        final IntSupplier orig;
        final State st;

        Ticks(IntSupplier orig, State st) { this.orig = orig; this.st = st; }

        @Override
        public int getAsInt() {
            int base = orig.getAsInt();
            if (!st.active()) return base;
            return Math.max(1, (int) Math.round(base / st.speed));
        }
    }

    private static final class Ops implements IntSupplier {
        final IntSupplier orig;
        final State st;

        Ops(IntSupplier orig, State st) { this.orig = orig; this.st = st; }

        @Override
        public int getAsInt() {
            int base = orig.getAsInt();
            if (!st.active()) return base;
            long v = (long) base * st.parallel;
            return (int) Math.min(v, Integer.MAX_VALUE);
        }
    }

    private static final class EnergyHandler implements InvocationHandler {
        final Object orig;
        final State st;

        EnergyHandler(Object orig, State st) { this.orig = orig; this.st = st; }

        @Override
        public Object invoke(Object proxy, Method m, Object[] args) throws Throwable {
            if (m.getDeclaringClass() == Object.class) {
                return switch (m.getName()) {
                    case "hashCode" -> System.identityHashCode(proxy);
                    case "equals" -> proxy == args[0];
                    default -> "mekmulti-energy-wrapper";
                };
            }
            Object value = m.invoke(orig, args);
            if (m.getName().equals("get") && m.getParameterCount() == 0
                && st.active() && Math.abs(st.energy - 1.0) > 1.0E-9 && value != null) {
                return flMultiply.invoke(value, flCreate.invoke(null, st.energy));
            }
            return value;
        }
    }

    /** Aplica (ou renova) o bônus na máquina. Chamado todo tick pelo controlador. */
    static void apply(BlockEntity machine, Level level, double speed, int parallel, double energy) {
        if (!isRecipeMachine(machine)) return;
        try {
            Object monitor = monitorField.get(machine);
            if (monitor == null) return;
            Object cached = getCachedRecipe.invoke(monitor, 0);
            if (cached == null) return; // máquina sem receita ativa no momento

            State st;
            Object ticks = fTicks.get(cached);
            if (ticks instanceof Ticks t) {
                st = t.st;
            } else {
                st = new State();
                fTicks.set(cached, new Ticks((IntSupplier) ticks, st));
            }
            if (!(fOps.get(cached) instanceof Ops)) {
                fOps.set(cached, new Ops((IntSupplier) fOps.get(cached), st));
            }
            Object pe = fEnergy.get(cached);
            if (pe != null && !(Proxy.isProxyClass(pe.getClass())
                && Proxy.getInvocationHandler(pe) instanceof EnergyHandler)) {
                Object wrapped = Proxy.newProxyInstance(flSupplier.getClassLoader(),
                    new Class<?>[]{flSupplier}, new EnergyHandler(pe, st));
                fEnergy.set(cached, wrapped);
            }

            st.level = level;
            st.speed = speed;
            st.parallel = parallel;
            st.energy = energy;
            st.expiry = level.getGameTime() + 10;
        } catch (Throwable t) {
            if (!errorLogged) {
                errorLogged = true;
                LOG.error("[mekmulti] Erro ao aplicar bônus na máquina", t);
            }
        }
    }
}
