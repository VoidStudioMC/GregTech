package gregtech.common.items;

import gregtech.api.GTValues;
import gregtech.api.capability.GregtechCapabilities;
import gregtech.api.capability.IElectricItem;
import gregtech.api.capability.impl.ElectricItem;
import gregtech.api.items.toolitem.ToolClasses;
import gregtech.common.creativetab.GTCreativeTabs;

import net.minecraft.block.state.IBlockState;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Enchantments;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ActionResult;
import net.minecraft.util.EnumActionResult;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;
import net.minecraftforge.common.capabilities.ICapabilityProvider;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;

import static gregtech.api.util.TextFormattingUtil.formatNumbers;

public final class ItemVajra extends Item {

    private static final long CAPACITY = 25_600_000L;
    private static final long COST = GTValues.V[GTValues.IV];

    public ItemVajra() {
        setRegistryName(GTValues.MODID, "vajra");
        setTranslationKey("gregtech.vajra");
        setCreativeTab(GTCreativeTabs.TAB_GREGTECH_TOOLS);
        setMaxStackSize(1);
        setFull3D();
        setHarvestLevel(ToolClasses.PICKAXE, 5);
        setHarvestLevel(ToolClasses.AXE, 5);
        setHarvestLevel(ToolClasses.SHOVEL, 5);
    }

    @Override
    public ICapabilityProvider initCapabilities(ItemStack stack, @Nullable NBTTagCompound nbt) {
        return new ElectricItem(stack, CAPACITY, GTValues.IV, true, false, true);
    }

    private static IElectricItem battery(ItemStack stack) {
        return stack.getCapability(GregtechCapabilities.CAPABILITY_ELECTRIC_ITEM, null);
    }

    @Override
    public float getDestroySpeed(ItemStack stack, IBlockState state) {
        // Let Forge handle hardness, protection checks and drops through the normal harvest path.
        return battery(stack).canUse(COST) ? 1_000_000.0F : 0.0F;
    }

    @Override
    public boolean canHarvestBlock(IBlockState state, ItemStack stack) {
        return battery(stack).canUse(COST);
    }

    @Override
    public boolean onBlockStartBreak(ItemStack stack, BlockPos pos, EntityPlayer player) {
        if (player.isCreative() || battery(stack).canUse(COST)) return false;
        if (!player.world.isRemote) {
            player.sendStatusMessage(new TextComponentTranslation("item.gregtech.vajra.empty"), true);
        }
        return true;
    }

    @Override
    public boolean onBlockDestroyed(ItemStack stack, World world, IBlockState state, BlockPos pos,
                                    EntityLivingBase entity) {
        if (!world.isRemote && !(entity instanceof EntityPlayer player && player.isCreative())) {
            battery(stack).discharge(COST, GTValues.IV, true, false, false);
        }
        return true;
    }

    @Override
    public ActionResult<ItemStack> onItemRightClick(World world, EntityPlayer player, EnumHand hand) {
        ItemStack stack = player.getHeldItem(hand);
        if (!player.isSneaking()) return ActionResult.newResult(EnumActionResult.PASS, stack);
        if (!world.isRemote) {
            boolean enabled = toggleSilkTouch(stack);
            player.sendStatusMessage(new TextComponentTranslation(enabled ? "item.gregtech.vajra.enabled" :
                    "item.gregtech.vajra.disabled"), true);
        }
        return ActionResult.newResult(EnumActionResult.SUCCESS, stack);
    }

    private static boolean hasSilkTouch(ItemStack stack) {
        return EnchantmentHelper.getEnchantmentLevel(Enchantments.SILK_TOUCH, stack) > 0;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public boolean hasEffect(ItemStack stack) {
        return !hasSilkTouch(stack) && super.hasEffect(stack);
    }

    static int getColor(ItemStack stack, int tintIndex) {
        if (tintIndex != 0) return -1;
        return hasSilkTouch(stack) ? 0x00F0FF : 0xF51B1C;
    }

    static boolean toggleSilkTouch(ItemStack stack) {
        Map<Enchantment, Integer> enchantments = EnchantmentHelper.getEnchantments(stack);
        boolean enabled = enchantments.remove(Enchantments.SILK_TOUCH) == null;
        if (enabled) enchantments.put(Enchantments.SILK_TOUCH, 1);
        EnchantmentHelper.setEnchantments(enchantments, stack);
        return enabled;
    }

    @Override
    public boolean showDurabilityBar(ItemStack stack) {
        return true;
    }

    @Override
    public double getDurabilityForDisplay(ItemStack stack) {
        return 1.0 - (double) battery(stack).getCharge() / CAPACITY;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void addInformation(ItemStack stack, @Nullable World world, List<String> lines, ITooltipFlag flag) {
        lines.add(I18n.format("item.gregtech.vajra.charge", formatNumbers(battery(stack).getCharge()),
                formatNumbers(CAPACITY)));
        lines.add(I18n.format("item.gregtech.vajra.cost", formatNumbers(COST)));
        lines.add(I18n.format("item.gregtech.vajra.toggle"));
    }
}
