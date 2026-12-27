package gregtech.common.items.behaviors;

import gregtech.api.items.metaitem.stats.IItemBehaviour;
import gregtech.common.metatileentities.multi.electric.generator.WindTurbineMath;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ActionResult;
import net.minecraft.util.EnumHand;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;

public final class AnemometerBehavior implements IItemBehaviour {

    @Override
    public ActionResult<ItemStack> onItemRightClick(World world, EntityPlayer player, EnumHand hand) {
        if (!world.isRemote) {
            BlockPos pos = player.getPosition();
            double wind = world.provider.hasSkyLight() && world.canSeeSky(pos) ?
                    WindTurbineMath.strength(world, pos.getY()) : 0;
            player.sendMessage(new TextComponentTranslation("behavior.anemometer.reading",
                    Math.round(wind * 100), pos.getY()));
        }
        return success(player.getHeldItem(hand));
    }
}
