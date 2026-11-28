package com.exiledradio.updateaquaticbackport.mechanics;

import com.exiledradio.updateaquaticbackport.UpdateAquaticBackport;

import net.minecraft.advancements.Advancement;
import net.minecraft.advancements.Criterion;
import net.minecraft.advancements.critereon.EffectsChangedTrigger;
import net.minecraft.advancements.critereon.MinMaxBounds;
import net.minecraft.advancements.critereon.MobEffectsPredicate;
import net.minecraft.potion.Potion;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.common.registry.ForgeRegistries;

import java.lang.reflect.Field;
import java.util.Map;

/**
 * "How Did We Get Here?" (nether/all_effects) needs 1.13's three new effects too: Slow Falling, Conduit Power and
 * Dolphin's Grace (1.13-pre6; 1.13's {@code all_effects.json}). Each that this mod registered is added to the
 * criterion's effect list, as an effect with no conditions, as the advancement file lists every effect.
 *
 * <p>1.12.2 reads that advancement only from Minecraft's own jar or a world's data folder, never from a mod, so the
 * loaded criterion is edited in place. Advancements load again on {@code /reload}, so each server tick checks
 * whether the loaded advancement is still the one edited.
 */
@Mod.EventBusSubscriber(modid = UpdateAquaticBackport.MOD_ID)
public final class AllEffectsAdvancement {

    static final ResourceLocation ID = new ResourceLocation("minecraft", "nether/all_effects");
    static final String[] EFFECTS = {"slow_falling", "conduit_power", "dolphins_grace"};

    private static Advancement edited;

    private AllEffectsAdvancement() {
    }

    @SubscribeEvent
    public static void tick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.START) {
            return;
        }
        MinecraftServer server = FMLCommonHandler.instance().getMinecraftServerInstance();
        if (server == null || server.getAdvancementManager() == null) {
            return;
        }
        Advancement advancement = server.getAdvancementManager().getAdvancement(ID);
        if (advancement != null && advancement != edited) {
            edited = advancement;
            add(advancement);
        }
    }

    /** @return the effects the criterion asks for, or null if it is not vanilla's shape */
    @SuppressWarnings("unchecked")
    public static Map<Potion, MobEffectsPredicate.InstancePredicate> effects(Advancement advancement) {
        Criterion criterion = advancement.getCriteria().get("all_effects");
        if (criterion == null || !(criterion.getCriterionInstance() instanceof EffectsChangedTrigger.Instance)) {
            return null;
        }
        try {
            Object predicate = only(EffectsChangedTrigger.Instance.class, MobEffectsPredicate.class).get(criterion.getCriterionInstance());
            return (Map<Potion, MobEffectsPredicate.InstancePredicate>) only(MobEffectsPredicate.class, Map.class).get(predicate);
        } catch (ReflectiveOperationException | RuntimeException e) {
            return null;
        }
    }

    static void add(Advancement advancement) {
        Map<Potion, MobEffectsPredicate.InstancePredicate> effects = effects(advancement);
        if (effects == null) {
            UpdateAquaticBackport.LOGGER.warn("{} is not vanilla's; 1.13's effects are not added to it", ID);
            return;
        }
        for (String name : EFFECTS) {
            Potion potion = ForgeRegistries.POTIONS.getValue(new ResourceLocation(UpdateAquaticBackport.MOD_ID, name));
            if (potion != null && !effects.containsKey(potion)) {
                effects.put(potion, new MobEffectsPredicate.InstancePredicate(MinMaxBounds.UNBOUNDED, MinMaxBounds.UNBOUNDED, null, null));
            }
        }
    }

    /** The one field of a type in a class (vanilla's names differ between development and release). */
    private static Field only(Class<?> owner, Class<?> type) throws NoSuchFieldException {
        Field found = null;
        for (Field f : owner.getDeclaredFields()) {
            if (type.isAssignableFrom(f.getType()) && !java.lang.reflect.Modifier.isStatic(f.getModifiers())) {
                if (found != null) {
                    throw new NoSuchFieldException("two " + type.getSimpleName() + " fields in " + owner.getSimpleName());
                }
                found = f;
            }
        }
        if (found == null) {
            throw new NoSuchFieldException(type.getSimpleName() + " in " + owner.getSimpleName());
        }
        found.setAccessible(true);
        return found;
    }
}
