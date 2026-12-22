package com.fuzzey.villagertrade;

import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.npc.Villager;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.List;

@Mod(VillagerTradeControl.MOD_ID)
public class VillagerTradeControl {
    public static final String MOD_ID = "villagertrade";
    private static final String LOCK_TAG = "VillagerTradeControlLocked";

    private static final ForgeConfigSpec.Builder BUILDER = new ForgeConfigSpec.Builder();
    private static final ForgeConfigSpec.ConfigValue<List<? extends String>> CUSTOM_ENTITY_TYPES;
    private static final ForgeConfigSpec.BooleanValue PLAY_BLOCKED_SOUND;
    private static final ForgeConfigSpec.DoubleValue BLOCKED_SOUND_VOLUME;
    private static final ForgeConfigSpec.DoubleValue BLOCKED_SOUND_PITCH;
    public static final ForgeConfigSpec COMMON_CONFIG;

    static {
        BUILDER.push("custom_merchant_entities");
        CUSTOM_ENTITY_TYPES = BUILDER
                .comment("Additional modded merchant entity type IDs. Vanilla villagers are handled by profession.")
                .defineList("entity_ids", List.of("minecraft:wandering_trader"),
                        value -> value instanceof String s && ResourceLocation.tryParse(s) != null);
        BUILDER.pop();

        BUILDER.push("blocked_interaction_sound");
        PLAY_BLOCKED_SOUND = BUILDER.define("enabled", true);
        BLOCKED_SOUND_VOLUME = BUILDER.defineInRange("volume", 1.0D, 0.0D, 4.0D);
        BLOCKED_SOUND_PITCH = BUILDER.defineInRange("pitch", 1.0D, 0.5D, 2.0D);
        BUILDER.pop();
        COMMON_CONFIG = BUILDER.build();
    }

    public VillagerTradeControl() {
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, COMMON_CONFIG);
        MinecraftForge.EVENT_BUS.register(this);
    }

    private static ResourceLocation entityTypeId(Entity entity) {
        return ForgeRegistries.ENTITY_TYPES.getKey(entity.getType());
    }

    private static boolean isConfiguredCustomMerchant(Entity entity) {
        ResourceLocation id = entityTypeId(entity);
        return id != null && CUSTOM_ENTITY_TYPES.get().contains(id.toString());
    }

    private static boolean isLocked(Entity entity) {
        return entity.getPersistentData().getBoolean(LOCK_TAG);
    }

    private static void setLocked(Entity entity, boolean locked) {
        entity.getPersistentData().putBoolean(LOCK_TAG, locked);
    }

    private static String professionId(Villager villager) {
        ResourceLocation id = BuiltInRegistries.VILLAGER_PROFESSION.getKey(villager.getVillagerData().getProfession());
        return id == null ? "minecraft:none" : id.toString();
    }

    private static boolean isProfession(Entity entity, String profession) {
        return entity instanceof Villager villager && professionId(villager).equals(profession);
    }

    @net.minecraftforge.eventbus.api.SubscribeEvent
    public void onEntityInteract(PlayerInteractEvent.EntityInteract event) {
        if (event.getLevel().isClientSide() || event.getHand() != InteractionHand.MAIN_HAND) return;

        Entity target = event.getTarget();
        if (isLocked(target)) {
            event.setCancellationResult(net.minecraft.world.InteractionResult.FAIL);
            event.setCanceled(true);
            if (PLAY_BLOCKED_SOUND.get()) {
                event.getLevel().playSound(null, target.blockPosition(), SoundEvents.VILLAGER_NO,
                        SoundSource.NEUTRAL, BLOCKED_SOUND_VOLUME.get().floatValue(),
                        BLOCKED_SOUND_PITCH.get().floatValue());
            }
        }
    }

    @net.minecraftforge.eventbus.api.SubscribeEvent
    public void onRegisterCommands(RegisterCommandsEvent event) {
        var root = Commands.literal("villagertrade")
                .requires(source -> source.hasPermission(2));

        for (String profession : vanillaProfessions()) {
            root.then(Commands.literal(profession)
                    .then(Commands.literal("disable")
                            .then(Commands.argument("targets", EntityArgument.entities())
                                    .executes(ctx -> setProfessionLocked(ctx.getSource(),
                                            EntityArgument.getEntities(ctx, "targets"), profession, true))))
                    .then(Commands.literal("enable")
                            .then(Commands.argument("targets", EntityArgument.entities())
                                    .executes(ctx -> setProfessionLocked(ctx.getSource(),
                                            EntityArgument.getEntities(ctx, "targets"), profession, false))))
                    .then(Commands.literal("toggle")
                            .then(Commands.argument("targets", EntityArgument.entities())
                                    .executes(ctx -> toggleProfession(ctx.getSource(),
                                            EntityArgument.getEntities(ctx, "targets"), profession)))));
        }

        root.then(Commands.literal("custom")
                .then(Commands.literal("disable")
                        .then(Commands.argument("targets", EntityArgument.entities())
                                .executes(ctx -> setCustomLocked(ctx.getSource(),
                                        EntityArgument.getEntities(ctx, "targets"), true))))
                .then(Commands.literal("enable")
                        .then(Commands.argument("targets", EntityArgument.entities())
                                .executes(ctx -> setCustomLocked(ctx.getSource(),
                                        EntityArgument.getEntities(ctx, "targets"), false))))
                .then(Commands.literal("toggle")
                        .then(Commands.argument("targets", EntityArgument.entities())
                                .executes(ctx -> toggleCustom(ctx.getSource(),
                                        EntityArgument.getEntities(ctx, "targets")))));

        event.getDispatcher().register(root);
    }

    private static List<String> vanillaProfessions() {
        return List.of("none", "armorer", "butcher", "cartographer", "cleric", "farmer",
                "fisherman", "fletcher", "leatherworker", "librarian", "mason",
                "nitwit", "shepherd", "toolsmith", "weaponsmith");
    }

    private static int setProfessionLocked(net.minecraft.commands.CommandSourceStack source,
                                           Iterable<? extends Entity> entities, String profession, boolean locked) {
        int changed = 0, mismatch = 0;
        for (Entity entity : entities) {
            if (!isProfession(entity, "minecraft:" + profession)) { mismatch++; continue; }
            setLocked(entity, locked);
            changed++;
        }
        final int count = changed;
        source.sendSuccess(() -> Component.literal("Trading " + (locked ? "disabled" : "enabled")
                + " for " + count + " " + profession + " villager(s)."), true);
        if (mismatch > 0) source.sendFailure(Component.literal(mismatch
                + " target(s) were not villagers with profession " + profession + "."));
        return changed;
    }

    private static int toggleProfession(net.minecraft.commands.CommandSourceStack source,
                                        Iterable<? extends Entity> entities, String profession) {
        int changed = 0;
        for (Entity entity : entities) {
            if (!isProfession(entity, "minecraft:" + profession)) continue;
            setLocked(entity, !isLocked(entity));
            changed++;
        }
        final int count = changed;
        source.sendSuccess(() -> Component.literal("Toggled trading lock for " + count
                + " " + profession + " villager(s)."), true);
        return changed;
    }

    private static int setCustomLocked(net.minecraft.commands.CommandSourceStack source,
                                       Iterable<? extends Entity> entities, boolean locked) {
        int changed = 0, unsupported = 0;
        for (Entity entity : entities) {
            if (!isConfiguredCustomMerchant(entity)) { unsupported++; continue; }
            setLocked(entity, locked);
            changed++;
        }
        final int count = changed;
        source.sendSuccess(() -> Component.literal("Trading " + (locked ? "disabled" : "enabled")
                + " for " + count + " configured custom merchant(s)."), true);
        if (unsupported > 0) source.sendFailure(Component.literal(unsupported
                + " target(s) are not listed under custom_merchant_entities in the config."));
        return changed;
    }

    private static int toggleCustom(net.minecraft.commands.CommandSourceStack source,
                                    Iterable<? extends Entity> entities) {
        int changed = 0;
        for (Entity entity : entities) {
            if (!isConfiguredCustomMerchant(entity)) continue;
            setLocked(entity, !isLocked(entity));
            changed++;
        }
        final int count = changed;
        source.sendSuccess(() -> Component.literal("Toggled trading lock for "
                + count + " configured custom merchant(s)."), true);
        return changed;
    }
}
