package net.crucibleadditions.devtools;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.Comparator;
import java.util.Deque;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

import com.leclowndu93150.thaumaturge.api.aspect.AspectInstance;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;
import com.leclowndu93150.thaumaturge.api.aura.AuraHelper;
import com.leclowndu93150.thaumaturge.api.wands.WandAccess;
import com.leclowndu93150.thaumaturge.content.crucible.BlockEntityCrucible;
import com.leclowndu93150.thaumaturge.content.wands.ItemWand;
import com.leclowndu93150.thaumaturge.registry.TTBlocks;
import com.leclowndu93150.thaumaturge.registry.TTDataComponents;
import com.leclowndu93150.thaumaturge.registry.TTItems;
import com.leclowndu93150.thaumaturge.registry.TTWandParts;

import net.crucibleadditions.CrucibleAdditions;
import net.crucibleadditions.CrucibleExt;
import net.crucibleadditions.FocusBlock;
import net.crucibleadditions.FocusBlockEntity;
import net.crucibleadditions.Primal;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.capability.IFluidHandler;

/**
 * Dev client only ({@code ./gradlew runShots}): makes a flat world, builds a crucible with poles and works every crystal effect
 * through the real block, crucible and wand code, printing {@code [check] PASS/FAIL} lines and saving screenshots to the folder
 * in the system property {@code crucibleadditions.shots}. Then quits.
 */
@Mod("crucibleadditions_devtools")
public final class ShotDriver {
    private static final String WORLD = "crucible_shots";
    private static final BlockPos CRUCIBLE = new BlockPos(0, -60, 4);
    private static final BlockPos BARE = new BlockPos(8, -60, 4);
    private static final BlockPos PLACING = new BlockPos(-8, -60, 4);

    private final Deque<Step> steps = new ArrayDeque<>();
    private int wait;
    private int failures;
    private float fluxMark;
    private float fluxAfter;
    private int aspectMark;
    private int gooMark;
    private int wandMark;

    private record Step(String name, BooleanSupplier until, Runnable action) {
    }

    public ShotDriver(IEventBus modBus) {
        if (System.getProperty("crucibleadditions.shots") == null) {
            return;
        }
        NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post.class, event -> tick());
        plan();
    }

    private void then(String name, int ticks, Runnable action) {
        steps.add(new Step(name, () -> true, action));
        steps.add(new Step(name + " wait", null, () -> wait = ticks));
    }

    private void plan() {
        steps.add(new Step("title", () -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.screen instanceof net.minecraft.client.gui.screens.AccessibilityOnboardingScreen) {
                mc.options.onboardAccessibility = false;
                mc.setScreen(new TitleScreen());
            }
            return mc.screen instanceof TitleScreen;
        }, this::createWorld));
        steps.add(new Step("in world", () -> Minecraft.getInstance().player != null && Minecraft.getInstance().getSingleplayerServer() != null
                && Minecraft.getInstance().screen == null, () -> wait = 60));
        then("build", 40, this::build);
        then("placement rules", 20, this::placement);

        // Ignis heats with no fire under the crucible; Aqua fills it.
        then("ignis + aqua", 220, () -> poles(Primal.IGNIS, Primal.AQUA));
        then("check ignis + aqua", 5, this::checkIgnisAqua);
        then("view", 30, () -> view(1.3, -59.7, 1.9, 0.5, -59.5, 4.5));
        then("shot boiling", 5, () -> shot("01_ignis_aqua"));
        then("closeup", 30, () -> view(-2.1, -60, 3.7, -0.75, -59.5, 4.5));
        then("shot closeup", 5, () -> shot("02_focus_closeup"));
        then("front", 30, () -> view(-2.2, -61.1, 4.5, -1.0, -59.5, 4.5));
        then("shot front", 5, () -> shot("02b_focus_front"));
        then("status click", 10, () -> {
            Minecraft mc = Minecraft.getInstance();
            mc.options.hideGui = false;
            mc.player.getInventory().selected = 8;
            mc.player.getInventory().setItem(8, ItemStack.EMPTY);
            mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(CRUCIBLE.east()), Direction.EAST, CRUCIBLE.east(), false));
        });
        then("shot status", 5, () -> shot("02c_focus_status"));
        then("pry", 20, this::pry);
        then("check pry on client", 5, () -> {
            check("client sees the pried crystal gone", clientPole(CRUCIBLE.east()).crystal().isEmpty());
            check("client still sees the full one", clientPole(CRUCIBLE.west()).primal() == Primal.IGNIS);
        });

        // Terra: a craft now and then comes out twice.
        then("terra", 30, () -> poles(Primal.TERRA, Primal.IGNIS));
        then("crafts", 10, this::crafts);
        then("check terra", 5, this::checkTerra);

        // Aer and Ordo when the crucible is emptied, against a crucible with no poles.
        then("aer + ordo", 30, () -> poles(Primal.AER, Primal.ORDO));
        then("spills", 10, this::spills);

        // Perditio drinks flux from the aura.
        then("perditio", 30, () -> {
            poles(Primal.PERDITIO, Primal.AQUA);
            server(player -> {
                ServerLevel level = player.serverLevel();
                crucible(level).ifPresent(c -> ((CrucibleExt) c).crucibleadditions$setAspects(com.leclowndu93150.thaumaturge.api.aspect.AspectList.EMPTY));
                AuraHelper.addFlux(level, CRUCIBLE, 30.0F);
                fluxMark = AuraHelper.getFlux(level, CRUCIBLE);
            });
        });
        then("perditio wait", 260, () -> { });
        then("check perditio", 5, this::checkPerditio);

        // Vacuos: the wand burns Aer and Perditio and unmakes the crucible's aspects without flux.
        then("vacuos", 30, () -> poles(Primal.AER, Primal.PERDITIO));
        then("vacuos wand", 30, () -> wand(Primal.AER, Primal.PERDITIO));
        then("check vacuos", 20, this::checkVacuos);
        then("check vacuos on client", 5, () -> check("client sees both crystals gone after Vacuos",
                clientPole(CRUCIBLE.west()).crystal().isEmpty() && clientPole(CRUCIBLE.east()).crystal().isEmpty()));

        // Victus: Terra and Aqua make soup; a bowl takes a serving.
        then("victus", 40, () -> poles(Primal.TERRA, Primal.AQUA));
        then("victus wand", 30, () -> wand(Primal.TERRA, Primal.AQUA));
        then("check victus", 5, this::checkVictus);
        then("view soup", 30, () -> view(0.5, -59.3, 2.9, 0.5, -59.3, 4.5));
        then("shot soup", 5, () -> shot("03_victus_soup"));
        then("bowl", 10, this::bowl);
        then("eat", 40, this::eat);
        then("last bowls", 20, this::lastBowls);
        then("check soup on client", 5, () -> check("client sees the soup gone", clientPole(CRUCIBLE.west()).soup() == 0));
        then("view empty", 30, () -> view(0.5, -59.3, 2.9, 0.5, -59.3, 4.5));
        then("shot empty", 5, () -> shot("04_soup_gone"));

        // Lux: flux goo and gas around the crucible burn away; night vision.
        then("lux", 30, () -> poles(Primal.AER, Primal.IGNIS));
        then("lux wand", 20, () -> wand(Primal.AER, Primal.IGNIS, (level, crucible) -> {
            com.leclowndu93150.thaumaturge.content.taint.flux.PhysicalFlux.placeGoo(level, CRUCIBLE.offset(3, 0, 0), 4);
            com.leclowndu93150.thaumaturge.content.taint.flux.PhysicalFlux.placeGoo(level, CRUCIBLE.offset(0, 0, 3), 4);
            com.leclowndu93150.thaumaturge.content.taint.flux.PhysicalFlux.placeGas(level, CRUCIBLE.offset(-3, 1, -2), 4);
            gooMark = gooAround(level, CRUCIBLE);
            System.out.println("[check] lux: flux blocks before " + gooMark);
        }));
        then("check lux", 5, () -> server(player -> {
            check("there was flux to burn", gooMark > 0);
            check("Lux burned the flux around the crucible", gooAround(player.serverLevel(), CRUCIBLE) == 0);
            check("Lux gives night vision", player.hasEffect(MobEffects.NIGHT_VISION));
        }));

        // Potentia: five times the leaking for a minute.
        then("potentia", 30, () -> poles(Primal.IGNIS, Primal.ORDO));
        then("potentia wand", 100, () -> wand(Primal.IGNIS, Primal.ORDO, (level, crucible) -> {
            ((CrucibleExt) crucible).crucibleadditions$setAspects(com.leclowndu93150.thaumaturge.api.aspect.AspectList.EMPTY);
            crucible.getTank().fill(new FluidStack(Fluids.WATER, 1000), IFluidHandler.FluidAction.EXECUTE);
            crucible.addAspects(aspect(level, "aqua"), 40);
        }));
        then("check potentia", 5, () -> server(player -> {
            int left = crucible(player.serverLevel()).orElseThrow().getAspects().totalAmount();
            System.out.println("[check] potentia: aspects " + aspectMark + " -> " + left + " in 5 s");
            check("Potentia boils off about five times as fast", aspectMark - left >= 3);
            ((CrucibleExt) crucible(player.serverLevel()).orElseThrow()).crucibleadditions$setAspects(com.leclowndu93150.thaumaturge.api.aspect.AspectList.EMPTY);
            pole(player.serverLevel(), CRUCIBLE.west()).setPotentiaUntil(0);
        }));

        // Vitreus: aspects back into crystals.
        then("vitreus", 30, () -> poles(Primal.TERRA, Primal.AER));
        then("vitreus wand", 20, () -> wand(Primal.TERRA, Primal.AER, (level, crucible) -> {
            level.getEntitiesOfClass(ItemEntity.class, new AABB(CRUCIBLE).inflate(6)).forEach(ItemEntity::discard);
            ((CrucibleExt) crucible).crucibleadditions$setAspects(com.leclowndu93150.thaumaturge.api.aspect.AspectList.EMPTY);
            crucible.addAspects(aspect(level, "aer"), 12);
            crucible.addAspects(aspect(level, "ignis"), 7);
            crucible.addAspects(aspect(level, "terra"), 3);
        }));
        then("check vitreus", 5, () -> server(player -> {
            ServerLevel level = player.serverLevel();
            java.util.Map<Primal, Integer> made = new java.util.EnumMap<>(Primal.class);
            for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, new AABB(CRUCIBLE).inflate(6))) {
                Primal primal = Primal.of(item.getItem());
                if (primal != null) {
                    made.merge(primal, item.getItem().getCount(), Integer::sum);
                }
                item.discard();
            }
            var left = crucible(level).orElseThrow().getAspects();
            System.out.println("[check] vitreus: crystals " + made + ", left " + left.totalAmount());
            check("Vitreus made 2 Aer and 1 Ignis crystals", made.getOrDefault(Primal.AER, 0) == 2 && made.getOrDefault(Primal.IGNIS, 0) == 1 && made.size() == 2);
            check("and left the rest in the water", left.totalAmount() == 7 || left.totalAmount() == 6);
        }));

        // Permutatio: each aspect becomes another of the same order.
        then("permutatio", 30, () -> poles(Primal.PERDITIO, Primal.ORDO));
        then("permutatio wand", 20, () -> wand(Primal.PERDITIO, Primal.ORDO, (level, crucible) -> {
            ((CrucibleExt) crucible).crucibleadditions$setAspects(com.leclowndu93150.thaumaturge.api.aspect.AspectList.EMPTY);
            crucible.addAspects(aspect(level, "aer"), 10);
            crucible.addAspects(aspect(level, "victus"), 6);
        }));
        then("check permutatio", 5, () -> server(player -> {
            var left = crucible(player.serverLevel()).orElseThrow().getAspects();
            int primal = 0;
            int first = 0;
            boolean aerLeft = false;
            for (var entry : left.entries()) {
                int order = order(entry.aspect());
                if (order == 0) {
                    primal += entry.amount();
                } else if (order == 1) {
                    first += entry.amount();
                }
                aerLeft |= entry.aspect().is(ResourceLocation.fromNamespaceAndPath("thaumaturge", "aer"));
            }
            System.out.println("[check] permutatio: " + left.entries().stream().map(e -> e.aspect().getRegisteredName() + "x" + e.amount()).toList());
            check("Permutatio kept the orders: 10 primal, 6 of the first order", primal == 10 && first == 6);
            check("and changed the primal", !aerLeft);
        }));

        // Gelum: the crucible freezes and its aspects crawl out as a flux slime.
        then("gelum", 30, () -> poles(Primal.IGNIS, Primal.PERDITIO));
        then("gelum wand", 10, () -> wand(Primal.IGNIS, Primal.PERDITIO, (level, crucible) -> {
            level.getServer().setDifficulty(Difficulty.NORMAL, true);
            ((CrucibleExt) crucible).crucibleadditions$setAspects(com.leclowndu93150.thaumaturge.api.aspect.AspectList.EMPTY);
            crucible.getTank().fill(new FluidStack(Fluids.WATER, 1000), IFluidHandler.FluidAction.EXECUTE);
            crucible.addAspects(aspect(level, "terra"), 30);
        }));
        then("view gelum", 20, () -> view(1.3, -59.7, 1.9, 0.5, -59.5, 4.5));
        then("shot gelum", 5, () -> shot("05_gelum_slime"));
        then("check gelum", 5, () -> server(player -> {
            ServerLevel level = player.serverLevel();
            BlockEntityCrucible crucible = crucible(level).orElseThrow();
            var slimes = level.getEntitiesOfClass(net.minecraft.world.entity.monster.Slime.class, new AABB(CRUCIBLE).inflate(8),
                    slime -> BuiltInRegistries.ENTITY_TYPE.getKey(slime.getType()).getPath().equals("thaumic_slime"));
            System.out.println("[check] gelum: slimes " + slimes.stream().map(slime -> slime.getSize()).toList() + ", flux " + fluxMark + " -> " + fluxAfter);
            check("Gelum emptied the crucible", crucible.getAspects().isEmpty() && crucible.getTank().isEmpty());
            check("into a flux slime of size 2", slimes.size() == 1 && slimes.get(0).getSize() == 2);
            check("with no flux in the aura", fluxAfter <= fluxMark + 0.01F);
            slimes.forEach(slime -> slime.discard());
            level.getServer().setDifficulty(Difficulty.PEACEFUL, true);
        }));

        then("done", 20, () -> {
            System.out.println("[check] " + (failures == 0 ? "ALL PASSED" : failures + " FAILED"));
            Minecraft.getInstance().stop();
        });
    }

    // ---- building ----

    private void build() {
        server(player -> {
            ServerLevel level = player.serverLevel();
            level.setDayTime(6000);
            var server = player.getServer();
            server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "thaumaturge research @a everything");
            for (BlockPos pos : new BlockPos[]{CRUCIBLE, BARE, PLACING}) {
                level.setBlockAndUpdate(pos.below(), Blocks.STONE.defaultBlockState());
                level.setBlockAndUpdate(pos, TTBlocks.CRUCIBLE.get().defaultBlockState());
            }
            player.teleportTo(level, 0.5, -60, 1.6, 0.0F, 30.0F);
        });
    }

    /** Places poles through the item, as a player would, and checks which placements the block refuses. */
    private void placement() {
        server(player -> {
            Item focus = CrucibleAdditions.CRUCIBLE_FOCUS_ITEM.get();
            ServerLevel level = player.serverLevel();
            check("first focus on the west wall", place(player, focus, Direction.WEST));
            check("and it is the anode", level.getBlockState(PLACING.west()).getValue(FocusBlock.POLARITY) == FocusBlock.Polarity.ANODE);
            check("focus beside the anode refused", !place(player, focus, Direction.NORTH));
            check("focus on top refused", !place(player, focus, Direction.UP));
            check("second focus on the opposite wall", place(player, focus, Direction.EAST));
            check("and it is the cathode", level.getBlockState(PLACING.east()).getValue(FocusBlock.POLARITY) == FocusBlock.Polarity.CATHODE);
            check("no third focus", !place(player, focus, Direction.NORTH) && !place(player, focus, Direction.SOUTH));
            player.serverLevel().setBlockAndUpdate(PLACING, Blocks.AIR.defaultBlockState());
            check("foci fall off with the crucible", player.serverLevel().getBlockState(PLACING.west()).isAir()
                    && player.serverLevel().getBlockState(PLACING.east()).isAir());
            player.serverLevel().getEntitiesOfClass(ItemEntity.class, new AABB(PLACING).inflate(4)).forEach(ItemEntity::discard);
        });
    }

    private static boolean place(ServerPlayer player, Item item, Direction face) {
        ItemStack stack = new ItemStack(item);
        Vec3 at = Vec3.atCenterOf(PLACING).add(face.getStepX() * 0.5, face.getStepY() * 0.5, face.getStepZ() * 0.5);
        var context = new BlockPlaceContext(player, InteractionHand.MAIN_HAND, stack, new BlockHitResult(at, face, PLACING, false));
        return ((BlockItem) item).place(context).consumesAction();
    }

    /** Fresh poles on the crucible (any old ones and their crystals are broken off), loaded the way a player loads them. */
    private void poles(Primal red, Primal blue) {
        server(player -> {
            ServerLevel level = player.serverLevel();
            level.setBlockAndUpdate(CRUCIBLE.west(), Blocks.AIR.defaultBlockState());
            level.setBlockAndUpdate(CRUCIBLE.east(), Blocks.AIR.defaultBlockState());
            var focus = CrucibleAdditions.CRUCIBLE_FOCUS.get().defaultBlockState();
            level.setBlockAndUpdate(CRUCIBLE.west(), focus.setValue(FocusBlock.FACING, Direction.EAST).setValue(FocusBlock.POLARITY, FocusBlock.Polarity.ANODE));
            level.setBlockAndUpdate(CRUCIBLE.east(), focus.setValue(FocusBlock.FACING, Direction.WEST).setValue(FocusBlock.POLARITY, FocusBlock.Polarity.CATHODE));
            insert(player, CRUCIBLE.west(), red);
            insert(player, CRUCIBLE.east(), blue);
            check("crystals in: " + red + " / " + blue, pole(level, CRUCIBLE.west()).primal() == red && pole(level, CRUCIBLE.east()).primal() == blue);
        });
    }

    private static void insert(ServerPlayer player, BlockPos pos, Primal primal) {
        ServerLevel level = player.serverLevel();
        ItemStack crystal = crystal(level, primal);
        player.setItemInHand(InteractionHand.MAIN_HAND, crystal);
        level.getBlockState(pos).useItemOn(crystal, level, player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
    }

    // ---- checks ----

    private void checkIgnisAqua() {
        server(player -> {
            ServerLevel level = player.serverLevel();
            BlockEntityCrucible crucible = crucible(level).orElseThrow();
            FocusBlockEntity red = pole(level, CRUCIBLE.west());
            FocusBlockEntity blue = pole(level, CRUCIBLE.east());
            System.out.println("[check] tank " + crucible.getTank().getFluidAmount() + " heat " + crucible.getHeat()
                    + " ignis " + red.charge() + " aqua " + blue.charge());
            check("Aqua filled the crucible", crucible.getTank().getFluidAmount() == crucible.getTank().getCapacity());
            check("Aqua spent 200 charge on a bucket", blue.charge() == FocusBlockEntity.MAX_CHARGE - 200);
            check("Ignis brought it to the boil with no fire", crucible.getHeat() > 150);
            check("Ignis spent no charge", red.charge() == FocusBlockEntity.MAX_CHARGE);
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            level.getBlockState(CRUCIBLE.east()).useWithoutItem(level, player, new BlockHitResult(Vec3.atCenterOf(CRUCIBLE.east()), Direction.UP, CRUCIBLE.east(), false));
            check("a spent crystal stays in its pole", blue.primal() == Primal.AQUA && player.getMainHandItem().isEmpty());
            level.getBlockState(CRUCIBLE.west()).useWithoutItem(level, player, new BlockHitResult(Vec3.atCenterOf(CRUCIBLE.west()), Direction.UP, CRUCIBLE.west(), false));
            check("a full crystal comes out by hand", red.crystal().isEmpty() && Primal.of(player.getMainHandItem()) == Primal.IGNIS);
            insert(player, CRUCIBLE.west(), Primal.IGNIS);
        });
    }

    private void crafts() {
        server(player -> {
            ServerLevel level = player.serverLevel();
            BlockEntityCrucible crucible = crucible(level).orElseThrow();
            Holder<IAspect> aer = aspect(level, "aer");
            TagKey<Item> quartz = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("c", "nuggets/quartz"));
            Item nugget = BuiltInRegistries.ITEM.getTag(quartz).orElseThrow().get(0).value();
            int made = 0;
            for (int i = 0; i < 60; i++) {
                crucible.getTank().fill(new FluidStack(Fluids.WATER, 1000), IFluidHandler.FluidAction.EXECUTE);
                crucible.addAspects(aer, 2);
                ItemStack left = crucible.attemptSmelt(new ItemStack(nugget), player);
                if (left == null || left.isEmpty()) {
                    made++;
                }
            }
            System.out.println("[check] crafts made " + made);
            check("60 crucible crafts", made == 60);
        });
    }

    private void checkTerra() {
        server(player -> {
            ServerLevel level = player.serverLevel();
            int crystals = 0;
            for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, new AABB(CRUCIBLE).inflate(6))) {
                if (Primal.of(item.getItem()) == Primal.AER) {
                    crystals += item.getItem().getCount();
                }
                item.discard();
            }
            FocusBlockEntity terra = pole(level, CRUCIBLE.west());
            System.out.println("[check] crystals from 60 crafts: " + crystals + ", terra charge " + terra.charge());
            check("Terra doubled some crafts", crystals > 60 && crystals < 80);
            check("Terra spent 15 a craft", terra.charge() == FocusBlockEntity.MAX_CHARGE - 15 * 60);
        });
    }

    private void spills() {
        server(player -> {
            ServerLevel level = player.serverLevel();
            Holder<IAspect> ignis = aspect(level, "ignis");
            float[] delta = new float[2];
            int[] goo = new int[2];
            BlockPos[] at = {BARE, CRUCIBLE};
            for (int i = 0; i < 2; i++) {
                BlockEntityCrucible crucible = (BlockEntityCrucible) level.getBlockEntity(at[i]);
                crucible.getTank().fill(new FluidStack(Fluids.WATER, 1000), IFluidHandler.FluidAction.EXECUTE);
                crucible.addAspects(ignis, 60);
                int before = gooAround(level, at[i]);
                float flux = AuraHelper.getFlux(level, at[i]);
                crucible.spillRemnants();
                delta[i] = AuraHelper.getFlux(level, at[i]) - flux;
                goo[i] = gooAround(level, at[i]) - before;
            }
            FocusBlockEntity aer = pole(level, CRUCIBLE.west());
            FocusBlockEntity ordo = pole(level, CRUCIBLE.east());
            System.out.println("[check] spill of 60 without poles: flux +" + delta[0] + ", goo " + goo[0] + "; with Aer and Ordo: flux +"
                    + delta[1] + ", goo " + goo[1] + "; aer " + aer.charge() + " ordo " + ordo.charge());
            check("Aer kept liquid flux off the ground", goo[1] == 0);
            check("Ordo held back a quarter of the flux", Math.abs(delta[1] - 45.0F) < 0.5F);
            check("Ordo spent charge", ordo.charge() == FocusBlockEntity.MAX_CHARGE - 60);
        });
    }

    private static int gooAround(ServerLevel level, BlockPos center) {
        int count = 0;
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-4, -2, -4), center.offset(4, 3, 4))) {
            if (BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos).getBlock()).getPath().contains("flux")) {
                count++;
            }
        }
        return count;
    }

    private void checkPerditio() {
        server(player -> {
            ServerLevel level = player.serverLevel();
            BlockEntityCrucible crucible = crucible(level).orElseThrow();
            float flux = AuraHelper.getFlux(level, CRUCIBLE);
            System.out.println("[check] perditio: flux " + fluxMark + " -> " + flux + ", crucible " + crucible.getAspects()
                    + ", perditio " + pole(level, CRUCIBLE.west()).charge());
            check("Perditio drew flux from the aura", flux < fluxMark - 0.5F);
            check("Perditio spent 20 a flux", pole(level, CRUCIBLE.west()).charge() % 20 == 0 && pole(level, CRUCIBLE.west()).charge() < FocusBlockEntity.MAX_CHARGE);
        });
    }

    private void wand(Primal a, Primal b) {
        wand(a, b, (level, crucible) -> {
            crucible.getTank().fill(new FluidStack(Fluids.WATER, 1000), IFluidHandler.FluidAction.EXECUTE);
            crucible.addAspects(aspect(level, "terra"), 30);
        });
    }

    /** Gets the crucible ready, then a wand full of vis on it, as a player in survival. */
    private void wand(Primal a, Primal b, java.util.function.BiConsumer<ServerLevel, BlockEntityCrucible> prep) {
        server(player -> {
            ServerLevel level = player.serverLevel();
            player.setGameMode(GameType.SURVIVAL);
            BlockEntityCrucible crucible = crucible(level).orElseThrow();
            prep.accept(level, crucible);
            aspectMark = crucible.getAspects().totalAmount();
            ItemStack wand = ItemWand.create(TTItems.WAND.get(), TTWandParts.CAP_IRON.get(), TTWandParts.ROD_WOOD.get(), false);
            for (Primal primal : Primal.values()) {
                wand = WandAccess.withVis(wand, primal.key(), 2500);
            }
            player.setItemInHand(InteractionHand.MAIN_HAND, wand);
            fluxMark = AuraHelper.getFlux(level, CRUCIBLE);
            wandMark = WandAccess.getVis(wand, a.key());
            player.gameMode.useItemOn(player, level, wand, InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(CRUCIBLE).add(0, 0.5, 0), Direction.UP, CRUCIBLE, false));
            fluxAfter = AuraHelper.getFlux(level, CRUCIBLE);
            check(a + " + " + b + ": both crystals burned", pole(level, CRUCIBLE.west()).crystal().isEmpty() && pole(level, CRUCIBLE.east()).crystal().isEmpty());
            player.setGameMode(GameType.CREATIVE);
        });
    }

    private void checkVacuos() {
        server(player -> {
            ServerLevel level = player.serverLevel();
            BlockEntityCrucible crucible = crucible(level).orElseThrow();
            int vis = WandAccess.getVis(player.getMainHandItem(), Primal.AER.key());
            System.out.println("[check] vacuos: aspects " + crucible.getAspects() + ", flux " + fluxMark + " -> " + AuraHelper.getFlux(level, CRUCIBLE)
                    + ", wand aer " + wandMark + " -> " + vis);
            check("Vacuos emptied the crucible's aspects", crucible.getAspects().isEmpty());
            System.out.println("[check] vacuos flux at the moment: " + fluxMark + " -> " + fluxAfter);
            check("half of its flux into the aura", Math.abs(fluxAfter - fluxMark - aspectMark * 0.5F) < 0.01F);
            check("and burned both crystals", pole(level, CRUCIBLE.west()).crystal().isEmpty() && pole(level, CRUCIBLE.east()).crystal().isEmpty());
            check("for 5 vis from the wand", vis == wandMark - 500);
            check("the water stays", crucible.getTank().getFluidAmount() > 0);
        });
    }

    private void checkVictus() {
        server(player -> {
            ServerLevel level = player.serverLevel();
            BlockEntityCrucible crucible = crucible(level).orElseThrow();
            FocusBlockEntity red = pole(level, CRUCIBLE.west());
            System.out.println("[check] victus: soup " + red.soup() + ", tank " + crucible.getTank().getFluidAmount());
            check("Victus made 8 bowls of soup from a bucket", red.soup() == 8);
            check("out of the water", crucible.getTank().isEmpty());
        });
    }

    private void bowl() {
        server(player -> {
            ServerLevel level = player.serverLevel();
            player.setGameMode(GameType.SURVIVAL);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BOWL, 2));
            player.gameMode.useItemOn(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(CRUCIBLE).add(0, 0.5, 0), Direction.UP, CRUCIBLE, false));
            boolean got = player.getInventory().contains(new ItemStack(CrucibleAdditions.VICTUS_SOUP.get()));
            System.out.println("[check] bowl: hand " + player.getMainHandItem() + ", soup left " + pole(level, CRUCIBLE.west()).soup());
            check("a bowl ladles out a serving", got && pole(level, CRUCIBLE.west()).soup() == 7);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.WATER_BUCKET));
            player.gameMode.useItemOn(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(CRUCIBLE).add(0, 0.5, 0), Direction.UP, CRUCIBLE, false));
            check("no water poured on the soup", crucible(level).orElseThrow().getTank().isEmpty());
            player.setGameMode(GameType.CREATIVE);
        });
    }

    /** A wand on the blue pole, whose Aqua crystal has been drawn on: it comes out, and breaks. */
    private void pry() {
        server(player -> {
            ServerLevel level = player.serverLevel();
            ItemStack wand = ItemWand.create(TTItems.WAND.get(), TTWandParts.CAP_IRON.get(), TTWandParts.ROD_WOOD.get(), false);
            player.setItemInHand(InteractionHand.MAIN_HAND, wand);
            player.gameMode.useItemOn(player, level, wand, InteractionHand.MAIN_HAND,
                    new BlockHitResult(Vec3.atCenterOf(CRUCIBLE.east()), Direction.EAST, CRUCIBLE.east(), false));
            boolean inInventory = false;
            for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
                inInventory |= Primal.of(player.getInventory().getItem(i)) == Primal.AQUA;
            }
            check("a wand pries out a spent crystal", pole(level, CRUCIBLE.east()).crystal().isEmpty());
            check("and it breaks", !inInventory);
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        });
    }

    private void lastBowls() {
        server(player -> {
            ServerLevel level = player.serverLevel();
            player.setGameMode(GameType.SURVIVAL);
            for (int i = 0; i < 7; i++) {
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BOWL));
                player.gameMode.useItemOn(player, level, player.getMainHandItem(), InteractionHand.MAIN_HAND,
                        new BlockHitResult(Vec3.atCenterOf(CRUCIBLE).add(0, 0.5, 0), Direction.UP, CRUCIBLE, false));
            }
            check("the soup runs out after 8 bowls", pole(level, CRUCIBLE.west()).soup() == 0);
            player.setGameMode(GameType.CREATIVE);
        });
    }

    private static int order(Holder<IAspect> aspect) {
        int order = 0;
        for (Holder<IAspect> component : aspect.value().components()) {
            order = Math.max(order, order(component) + 1);
        }
        return order;
    }

    private static FocusBlockEntity clientPole(BlockPos pos) {
        return (FocusBlockEntity) Minecraft.getInstance().level.getBlockEntity(pos);
    }

    private void eat() {
        server(player -> {
            player.setGameMode(GameType.SURVIVAL);
            player.getFoodData().setFoodLevel(10);
            ItemStack soup = new ItemStack(CrucibleAdditions.VICTUS_SOUP.get());
            ItemStack left = soup.finishUsingItem(player.serverLevel(), player);
            System.out.println("[check] ate soup: left " + left + ", food " + player.getFoodData().getFoodLevel());
            player.setGameMode(GameType.CREATIVE);
            check("the soup heals", player.hasEffect(MobEffects.REGENERATION));
            check("and leaves the bowl", left.is(Items.BOWL));
        });
    }

    // ---- helpers ----

    private void check(String what, boolean ok) {
        System.out.println("[check] " + (ok ? "PASS " : "FAIL ") + what);
        if (!ok) {
            failures++;
        }
    }

    private static java.util.Optional<BlockEntityCrucible> crucible(ServerLevel level) {
        return level.getBlockEntity(CRUCIBLE) instanceof BlockEntityCrucible crucible ? java.util.Optional.of(crucible) : java.util.Optional.empty();
    }

    private static FocusBlockEntity pole(ServerLevel level, BlockPos pos) {
        return (FocusBlockEntity) level.getBlockEntity(pos);
    }

    private static Holder<IAspect> aspect(ServerLevel level, String id) {
        return level.registryAccess().registryOrThrow(IAspect.REGISTRY_KEY)
                .getHolderOrThrow(ResourceKey.create(IAspect.REGISTRY_KEY, ResourceLocation.fromNamespaceAndPath("thaumaturge", id)));
    }

    private static ItemStack crystal(ServerLevel level, Primal primal) {
        ItemStack stack = new ItemStack(TTItems.ESSENTIA_CRYSTAL.get());
        stack.set(TTDataComponents.CRYSTAL_ASPECT.get(), new AspectInstance(aspect(level, primal.id), 1));
        return stack;
    }

    /** Stands the player at (x, y, z), looking at a point. */
    private static void view(double x, double y, double z, double tx, double ty, double tz) {
        Minecraft.getInstance().options.hideGui = true;
        double dx = tx - x;
        double dy = ty - (y + 1.62);
        double dz = tz - z;
        float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        float pitch = (float) -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
        server(player -> {
            player.getAbilities().flying = true;
            player.onUpdateAbilities();
            player.teleportTo(player.serverLevel(), x, y, z, yaw, pitch);
        });
    }

    private void tick() {
        if (wait > 0) {
            wait--;
            return;
        }
        Step step = steps.peek();
        if (step == null) {
            return;
        }
        if (step.until() == null) {
            steps.poll();
            step.action().run();
            return;
        }
        if (step.until().getAsBoolean()) {
            steps.poll();
            System.out.println("[shots] " + step.name());
            step.action().run();
        }
    }

    private void createWorld() {
        Minecraft mc = Minecraft.getInstance();
        Path saves = mc.gameDirectory.toPath().resolve("saves").resolve(WORLD);
        try {
            if (Files.exists(saves)) {
                try (var walk = Files.walk(saves)) {
                    walk.sorted(Comparator.reverseOrder()).map(Path::toFile).forEach(File::delete);
                }
            }
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
        GameRules rules = new GameRules();
        rules.getRule(GameRules.RULE_DAYLIGHT).set(false, null);
        rules.getRule(GameRules.RULE_WEATHER_CYCLE).set(false, null);
        rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
        LevelSettings settings = new LevelSettings(WORLD, GameType.CREATIVE, false, Difficulty.PEACEFUL, true, rules,
                WorldDataConfiguration.DEFAULT);
        mc.createWorldOpenFlows().createFreshLevel(WORLD, settings, new WorldOptions(1L, false, false),
                registries -> registries.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value()
                        .createWorldDimensions(), mc.screen);
    }

    private static void server(Consumer<ServerPlayer> action) {
        Minecraft mc = Minecraft.getInstance();
        var server = mc.getSingleplayerServer();
        server.execute(() -> {
            try {
                action.accept(server.getPlayerList().getPlayers().get(0));
            } catch (RuntimeException e) {
                System.out.println("[check] FAIL exception " + e);
                e.printStackTrace();
            }
        });
    }

    private static void shot(String name) {
        Minecraft mc = Minecraft.getInstance();
        File dir = new File(System.getProperty("crucibleadditions.shots"));
        dir.mkdirs();
        Screenshot.grab(dir, name + ".png", mc.getMainRenderTarget(), message -> System.out.println("[shots] " + message.getString()));
    }
}
