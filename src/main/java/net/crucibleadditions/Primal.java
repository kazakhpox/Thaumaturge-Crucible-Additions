package net.crucibleadditions;

import com.leclowndu93150.thaumaturge.api.aspect.AspectInstance;
import com.leclowndu93150.thaumaturge.api.aspect.IAspect;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/** The six primal aspects a crucible focus takes, read off a Thaumaturge vis crystal ({@code thaumaturge:essentia_crystal}). */
public enum Primal {
    AER(0xFFFF7E),
    ORDO(0xD5D4EC),
    IGNIS(0xFF5A01),
    TERRA(0x56C000),
    AQUA(0x3CD4FC),
    PERDITIO(0x404040);

    public static final ResourceLocation CRYSTAL = ResourceLocation.fromNamespaceAndPath("thaumaturge", "essentia_crystal");
    private static final ResourceLocation CRYSTAL_ASPECT = ResourceLocation.fromNamespaceAndPath("thaumaturge", "crystal_aspect");

    public final int color;
    public final String id;

    Primal(int color) {
        this.color = color;
        this.id = name().toLowerCase(java.util.Locale.ROOT);
    }

    public ResourceKey<IAspect> key() {
        return ResourceKey.create(IAspect.REGISTRY_KEY, ResourceLocation.fromNamespaceAndPath("thaumaturge", id));
    }

    public Component title() {
        return Component.translatable("aspect.thaumaturge." + id);
    }

    /** The primal of a vis crystal, or null for anything else (a compound aspect's crystal included). */
    @Nullable
    public static Primal of(ItemStack stack) {
        if (stack.isEmpty() || !BuiltInRegistries.ITEM.getKey(stack.getItem()).equals(CRYSTAL)) {
            return null;
        }
        DataComponentType<?> type = BuiltInRegistries.DATA_COMPONENT_TYPE.get(CRYSTAL_ASPECT);
        if (type == null || !(stack.get(type) instanceof AspectInstance instance)) {
            return null;
        }
        ResourceLocation aspect = instance.aspect().unwrapKey().map(ResourceKey::location).orElse(null);
        if (aspect == null || !aspect.getNamespace().equals("thaumaturge")) {
            return null;
        }
        for (Primal primal : values()) {
            if (primal.id.equals(aspect.getPath())) {
                return primal;
            }
        }
        return null;
    }
}
