package com.payangar.softleaves.foliage;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * The leaves a body tears off foliage as it moves, by its size and its speed. They come off the faces
 * open to the air, where the body goes through them or brushes against them, and keep to its
 * way: back along it where it enters, on with it where it comes out. Nothing flies inside a bush.
 */
public final class FoliageShedding {
    /** How far from a body a face is still shaken. */
    private static final double REACH = 0.25;

    /** Leaves per block of surface gone through: {@code speed * (LINEAR + QUADRATIC * speed)}. */
    private static final double LINEAR = 28.0;

    private static final double QUADRATIC = 70.0;

    /** Faster than this, in blocks per tick, a body tears off no more leaves. */
    private static final double MOST_IMPACT = 1.2;

    /** Coming out from below, however slowly, a body lets fall what it loosened on its way: as if this fast. */
    private static final double LEAST_FALL = 0.4;

    /** Leaves per block of surface brushed, and per block travelled along it. */
    private static final double BRUSHED = 3.5;

    /** What a body tears off at most in a tick, give or take the rounding. */
    private static final int MAX_LEAVES = 84;

    /** The launch, in blocks per tick: what the impact gives, and what is kept of the body's movement. */
    private static final double MIN_LAUNCH = 0.03;

    private static final double LAUNCH_PER_IMPACT = 0.4;
    private static final double MAX_LAUNCH = 0.45;

    /** What a leaf keeps of the movement of a body that brushes it. */
    private static final double CARRIED = 0.3;

    /** How far a body moves at most before its contacts are looked for again, in blocks. */
    private static final double STEP = 0.3;

    /** The shaft and the feathers of an arrow or a trident, half as wide as its box. */
    private static final double ARROW_WIDTH = 0.25;

    /** How much of its width a body keeps when it sneaks: it slips between the leaves. */
    private static final double SNEAKING = 0.5;

    /** Leaves are born just out of the block, which would hide them. */
    private static final double OUTSIDE = 0.06;

    private FoliageShedding() {}

    /** A leaf torn off a block, with its velocity in blocks per tick. */
    public record Leaf(BlockPos source, BlockState state, Vec3 position, Vec3 velocity) {}

    /** The room an entity takes in foliage. */
    public static AABB bodyOf(Entity entity) {
        return entity instanceof AbstractArrow
                ? AABB.ofSize(entity.position(), ARROW_WIDTH, ARROW_WIDTH, ARROW_WIDTH)
                : entity.getBoundingBox();
    }

    /** The part of an entity that tears leaves off, at the end of its known movement. */
    public static AABB tearingBodyOf(Entity entity) {
        AABB body = bodyOf(entity);
        if (entity.isClientAuthoritative()) {
            // The server goes on from where the client told it was, until the next word from it.
            body = body.move(entity.oldPosition().subtract(entity.position()));
        }
        double slack = (1.0 - SNEAKING) / 2.0;
        return entity.isShiftKeyDown()
                ? body.deflate(body.getXsize() * slack, 0.0, body.getZsize() * slack)
                : body;
    }

    /**
     * How many leaves a body tears off per block of surface, against an arrow: the wider it is, the more
     * leaves it pushes aside whole.
     */
    private static double tearingOf(AABB body) {
        return Math.min(1.0, Math.sqrt(ARROW_WIDTH / body.getXsize()));
    }

    /**
     * @param box the body's box, after its movements
     * @param movements how it moved this tick, in order
     */
    public static List<Leaf> shed(Level level, AABB box, List<Vec3> movements, RandomSource random) {
        List<Contact> contacts = new ArrayList<>();
        AABB body = box;
        for (Vec3 movement : movements.reversed()) {
            // Along its way: the box around a whole fast movement would hold much more than the body goes through.
            int steps = Math.max(1, Mth.ceil(movement.length() / STEP));
            Vec3 step = movement.scale(1.0 / steps);
            for (int left = steps - 1; left >= 0; left--) {
                touch(level, body.move(step.scale(-left)), step, movement, contacts);
            }
            body = body.move(movement.reverse());
        }
        // Too many leaves are fewer everywhere, rather than all from the first faces.
        double all = contacts.stream().mapToDouble(Contact::expected).sum();
        double share = Math.min(tearingOf(box), MAX_LEAVES / all);
        List<Leaf> leaves = new ArrayList<>();
        for (Contact contact : contacts) {
            for (int left = roundRandomly(random, contact.expected * share); left > 0; left--) {
                leaves.add(new Leaf(
                        contact.source,
                        contact.state,
                        pointOn(contact.area, random).add(contact.side.getUnitVec3().scale(OUTSIDE)),
                        launch(contact.side, contact.movement, contact.crossed, random)));
            }
        }
        return leaves;
    }

    /** A face the body goes through or brushes, and how many leaves come off it. */
    private record Contact(
            BlockPos source,
            BlockState state,
            Direction side,
            AABB area,
            Vec3 movement,
            boolean crossed,
            double expected) {}

    private static void touch(Level level, AABB box, Vec3 step, Vec3 movement, List<Contact> contacts) {
        AABB swept = box.expandTowards(step.reverse());
        BlockPos.MutableBlockPos beyond = new BlockPos.MutableBlockPos();
        for (BlockPos pos : BlockPos.betweenClosed(swept)) {
            BlockState state = level.getBlockState(pos);
            if (!(state.getBlock() instanceof LeavesBlock)) {
                continue;
            }
            for (Direction side : Direction.values()) {
                if (!isOpen(level, beyond.setWithOffset(pos, side))) {
                    continue;
                }
                boolean crossed = crosses(box, step.get(side.getAxis()), pos, side);
                AABB contact = contact(crossed ? box : swept, swept, pos, side);
                if (contact == null) {
                    continue;
                }
                double through = Math.abs(movement.get(side.getAxis()));
                double alongShare = Math.sqrt(Math.max(0.0, 1.0 - through * through / movement.lengthSqr()));
                double impact = crossed ? Math.min(MOST_IMPACT, through) : 0.0;
                if (crossed && side == Direction.DOWN && movement.y < 0.0) {
                    impact = Math.max(LEAST_FALL, impact);
                }
                double expected = areaOf(contact, side.getAxis())
                        * (impact * (LINEAR + QUADRATIC * impact) + alongShare * step.length() * BRUSHED);
                contacts.add(new Contact(pos.immutable(), state, side, contact, movement, crossed, expected));
            }
        }
    }

    /** Whether a leaf has room to fly there: neither foliage, a full block nor a fluid. */
    private static boolean isOpen(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return !(state.getBlock() instanceof LeavesBlock)
                && !state.isCollisionShapeFullBlock(level, pos)
                && state.getFluidState().isEmpty();
    }

    /** The part of a face in front of the body, flat along the face's axis; null when out of reach. */
    private static AABB contact(AABB body, AABB swept, BlockPos pos, Direction side) {
        AABB reach = swept.inflate(REACH);
        AABB face = new AABB(pos);
        Direction.Axis axis = side.getAxis();
        double plane = side.getAxisDirection() == Direction.AxisDirection.POSITIVE ? face.max(axis) : face.min(axis);
        if (plane < reach.min(axis) || plane > reach.max(axis)) {
            return null;
        }
        // Across the face, the body itself: leaves come from where it passes.
        for (Direction.Axis across : Direction.Axis.VALUES) {
            if (across != axis && (body.max(across) <= face.min(across) || body.min(across) >= face.max(across))) {
                return null;
            }
        }
        AABB shared = face.intersect(body);
        return switch (axis) {
            case X -> new AABB(plane, shared.minY, shared.minZ, plane, shared.maxY, shared.maxZ);
            case Y -> new AABB(shared.minX, plane, shared.minZ, shared.maxX, plane, shared.maxZ);
            case Z -> new AABB(shared.minX, shared.minY, plane, shared.maxX, shared.maxY, plane);
        };
    }

    /** Whether the front of the body went through the face during this movement, either way. */
    private static boolean crosses(AABB box, double through, BlockPos pos, Direction side) {
        Direction.Axis axis = side.getAxis();
        double front = through > 0.0 ? box.max(axis) : box.min(axis);
        double plane = pos.get(axis) + (side.getAxisDirection() == Direction.AxisDirection.POSITIVE ? 1.0 : 0.0);
        return (front - through < plane && plane <= front) || (front <= plane && plane < front - through);
    }

    private static double areaOf(AABB contact, Direction.Axis across) {
        return switch (across) {
            case X -> contact.getYsize() * contact.getZsize();
            case Y -> contact.getXsize() * contact.getZsize();
            case Z -> contact.getXsize() * contact.getYsize();
        };
    }

    private static Vec3 pointOn(AABB contact, RandomSource random) {
        return new Vec3(
                Mth.lerp(random.nextDouble(), contact.minX, contact.maxX),
                Mth.lerp(random.nextDouble(), contact.minY, contact.maxY),
                Mth.lerp(random.nextDouble(), contact.minZ, contact.maxZ));
    }

    /** Back along the way of the body where it enters, on with it where it comes out: never inside. */
    private static Vec3 launch(Direction side, Vec3 movement, boolean crossed, RandomSource random) {
        Vec3 out = side.getUnitVec3();
        double all = movement.length();
        double inwards = Math.min(0.0, movement.dot(out));
        Vec3 along = movement.subtract(out.scale(inwards));
        // Straight in, leaves burst all around; the more slanted the way, the closer they keep to it.
        double slant = along.length() / all;
        // Along a face, a body does not enter it: leaves leap aside and are carried along.
        double aside = crossed ? 0.0 : Math.max(0.0, 1.0 + 2.0 * inwards / all);
        boolean enters = inwards < 0.0 && aside == 0.0;
        double strength = crossed ? all : along.length() * 0.5;
        // Gentle at a walk, then more and more: only a crash or a shot throws leaves far.
        double launch = Math.min(MAX_LAUNCH, MIN_LAUNCH + LAUNCH_PER_IMPACT * strength * Math.sqrt(strength));
        double speed = launch * (0.6 + 0.8 * random.nextDouble());
        Vec3 way = enters
                ? movement.scale(-speed * Mth.lerp(slant, 0.4, 1.0) / all)
                : along.scale(crossed ? speed / all : Math.min(CARRIED, MAX_LAUNCH / all))
                        .add(out.scale(speed * Mth.lerp(aside, 0.4 - 0.25 * slant, 1.0)));
        Vec3 spread = new Vec3(random.nextDouble() - 0.5, random.nextDouble() - 0.5, random.nextDouble() - 0.5);
        spread = spread.subtract(out.scale(spread.dot(out))).scale(speed * Mth.lerp(aside, 1.3 - slant, 1.4));
        // The air lifts light leaves a little off the sides.
        double lift = side.getAxis().isHorizontal() ? speed * 0.35 : 0.0;
        return way.add(spread).add(0.0, lift, 0.0);
    }

    private static int roundRandomly(RandomSource random, double value) {
        int floor = (int) value;
        return random.nextFloat() < value - floor ? floor + 1 : floor;
    }
}
