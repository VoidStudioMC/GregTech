package gregtech.common.items;

import gregtech.Bootstrap;
import gregtech.api.GTValues;
import gregtech.api.capability.GregtechCapabilities;
import gregtech.api.capability.IElectricItem;

import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.init.Blocks;
import net.minecraft.init.Enchantments;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.profiler.Profiler;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.WorldProviderSurface;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraft.world.storage.WorldInfo;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ItemVajraTest {

    private ItemVajra vajra;
    private ItemStack stack;
    private IElectricItem battery;

    @BeforeEach
    void setup() {
        Bootstrap.perform();
        vajra = new ItemVajra();
        stack = new ItemStack(vajra);
        battery = stack.getCapability(GregtechCapabilities.CAPABILITY_ELECTRIC_ITEM, null);
    }

    @Test
    void requiresFullBlockCharge() {
        assertEquals(GTValues.IV, battery.getTier());
        assertEquals(25_600_000L, battery.getMaxCharge());
        battery.charge(9_999, GTValues.IV, true, false);
        assertEquals(0.0F, vajra.getDestroySpeed(stack, Blocks.STONE.getDefaultState()));
        battery.charge(1, GTValues.IV, true, false);
        assertTrue(vajra.getDestroySpeed(stack, Blocks.OBSIDIAN.getDefaultState()) >= 1500);
        assertEquals(10_000L, battery.getCharge());
    }

    @Test
    void onlyServerConsumesCharge() {
        battery.charge(20_000, GTValues.IV, true, false);
        World server = new MiningWorld(false);
        vajra.onBlockDestroyed(stack, new MiningWorld(true), Blocks.STONE.getDefaultState(), BlockPos.ORIGIN, null);
        assertEquals(20_000L, battery.getCharge());
        vajra.onBlockDestroyed(stack, server, Blocks.STONE.getDefaultState(), BlockPos.ORIGIN, null);
        assertEquals(10_000L, battery.getCharge());
        ItemVajra.toggleSilkTouch(stack);
        vajra.onBlockDestroyed(stack, server, Blocks.GLASS.getDefaultState(), BlockPos.ORIGIN, null);
        assertEquals(0L, battery.getCharge());
        assertFalse(vajra.canHarvestBlock(Blocks.STONE.getDefaultState(), stack));
    }

    @Test
    void coreColorReplacesEnchantmentGlint() {
        assertEquals(0xF51B1C, ItemVajra.getColor(stack, 0));
        ItemVajra.toggleSilkTouch(stack);
        assertFalse(stack.hasEffect());
        assertEquals(1, EnchantmentHelper.getEnchantmentLevel(Enchantments.SILK_TOUCH, stack));
        assertEquals(0x00F0FF, ItemVajra.getColor(stack.copy(), 0));
        ItemVajra.toggleSilkTouch(stack);
        assertEquals(0xF51B1C, ItemVajra.getColor(stack, 0));
    }

    @Test
    void silkTouchSurvivesCopyAndPreservesCharge() {
        battery.charge(50_000, GTValues.IV, true, false);
        assertTrue(ItemVajra.toggleSilkTouch(stack));
        ItemStack copy = stack.copy();
        assertEquals(1, EnchantmentHelper.getEnchantmentLevel(Enchantments.SILK_TOUCH, copy));
        assertFalse(ItemVajra.toggleSilkTouch(copy));
        assertEquals(0, EnchantmentHelper.getEnchantmentLevel(Enchantments.SILK_TOUCH, copy));
        assertEquals(50_000L, copy.getCapability(GregtechCapabilities.CAPABILITY_ELECTRIC_ITEM, null).getCharge());
    }

    private static class MiningWorld extends World {

        MiningWorld(boolean remote) {
            super(null, new WorldInfo(new NBTTagCompound()), new WorldProviderSurface(), new Profiler(), remote);
        }

        @Override
        protected IChunkProvider createChunkProvider() {
            throw new UnsupportedOperationException();
        }

        @Override
        protected boolean isChunkLoaded(int x, int z, boolean allowEmpty) {
            return false;
        }
    }
}
