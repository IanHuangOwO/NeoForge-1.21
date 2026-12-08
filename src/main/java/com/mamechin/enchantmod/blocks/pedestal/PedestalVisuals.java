package com.mamechin.enchantmod.blocks.pedestal;

import java.util.ArrayList;
import java.util.List;

import com.mamechin.enchantmod.registry.ModParticles;

import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * The client-side look of a pedestal's spin (moved out of {@link PedestalBlockEntity}): how far the flyer has turned, where the ribbons
 * start, and the glyph burst when the enchants are fixed. Reads the synced state of its pedestal; holds only client-side counters.
 */
public final class PedestalVisuals {
    /** The most ribbons drawn for one enchant; a high level drains hundreds of books, too many to draw each frame. */
    private static final int MAX_RIBBONS = 24;
    private static final float MAX_DEGREES_PER_TICK = 24;

    private final PedestalBlockEntity pedestal;
    /** How far the flyer has turned, in degrees. */
    private float angle;
    /** Ticks until the glyph burst of the enchant just fixed, once its power has visibly reached the item; -1 for none. */
    private int burstIn = -1;

    PedestalVisuals(PedestalBlockEntity pedestal) {
        this.pedestal = pedestal;
    }

    /** Where the books feeding the enchant charging now are: the front of each book's slot. For the ribbons. */
    public List<Vec3> feedSources() {
        return sources(pedestal.feeds());
    }

    /** Where the books of the enchant fixed last are, for its ribbons' tails. */
    public List<Vec3> trailSources() {
        return sources(pedestal.trail());
    }

    /** The book fronts of {@code list}, or of {@link #MAX_RIBBONS} feeds spread evenly over it when it is longer. */
    private List<Vec3> sources(List<PedestalBlockEntity.Feed> list) {
        List<Vec3> out = new ArrayList<>();
        List<PedestalBlockEntity.Book> books = pedestal.pickedBooks();
        Level level = pedestal.getLevel();
        int shown = Math.min(list.size(), MAX_RIBBONS);
        for (int i = 0; i < shown; i++) {
            PedestalBlockEntity.Feed f = list.get(i * list.size() / shown);
            if (f.book() < 0 || f.book() >= books.size()) continue;
            PedestalBlockEntity.Book b = books.get(f.book());
            out.add(ShelfSlot.front(b.shelf(), level.getBlockState(b.shelf()), b.slot()));
        }
        return out;
    }

    /** Degrees turned so far, smoothed with the partial tick. */
    public float angle(float partialTick) {
        return angle + pedestal.speed(partialTick) * MAX_DEGREES_PER_TICK * partialTick;
    }

    /** The enchants were fixed: burst the glyphs on the next tick. */
    void burstSoon() {
        burstIn = 0;
    }

    /** Client tick, before the pedestal counts its phase tick. */
    void tick() {
        if (burstIn >= 0 && burstIn-- == 0) burst();
        if (pedestal.busy()) angle = (angle + pedestal.speed(0) * MAX_DEGREES_PER_TICK) % 360;
    }

    private void burst() {
        Level level = pedestal.getLevel();
        Vec3 item = Vec3.atLowerCornerOf(pedestal.getBlockPos()).add(0.5, 1.625, 0.5);
        for (int i = 0; i < 24; i++) {
            double ex = item.x + spread(level, 0.3), ey = item.y + spread(level, 0.3), ez = item.z + spread(level, 0.3);
            level.addParticle(ModParticles.DRAIN_GLYPH.get(), ex, ey, ez, spread(level, 2.4), spread(level, 2.4), spread(level, 2.4));
        }
    }

    /** A random offset in [-width / 2, width / 2). */
    private static double spread(Level level, double width) {
        return (level.random.nextDouble() - 0.5) * width;
    }
}
