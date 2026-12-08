package gregtech.common.metatileentities.multi.multiblockpart;

import gregtech.api.capability.GregtechDataCodes;
import gregtech.api.capability.IRotorHolder;
import gregtech.api.metatileentity.IFastRenderMetaTileEntity;
import gregtech.api.metatileentity.MetaTileEntity;
import gregtech.api.metatileentity.interfaces.IGregTechTileEntity;
import gregtech.api.metatileentity.multiblock.MultiblockAbility;
import gregtech.api.unification.material.properties.PropertyKey;
import gregtech.client.renderer.texture.custom.WindRotorRenderer;
import gregtech.common.items.MetaItems;
import gregtech.common.items.behaviors.AbstractMaterialPartBehavior;
import gregtech.common.items.behaviors.TurbineRotorBehavior;
import gregtech.common.metatileentities.multi.electric.generator.MetaTileEntityLargeWindTurbine;

import net.minecraft.block.state.IBlockState;
import net.minecraft.item.ItemStack;
import net.minecraft.network.PacketBuffer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import codechicken.lib.render.CCRenderState;
import codechicken.lib.render.pipeline.IVertexOperation;
import codechicken.lib.vec.Matrix4;
import org.jetbrains.annotations.Nullable;

public class MetaTileEntityWindRotorHolder extends MetaTileEntityRotorHolder implements IFastRenderMetaTileEntity {

    public static final int MIN_WIND_HEIGHT = 64;
    public static final int FULL_WIND_HEIGHT = 192;

    private static final int CLEARANCE_RADIUS = 2;
    private static final int ACCELERATION = 64;
    private static final int DECELERATION = 128;
    private static final float MAX_DEGREES_PER_TICK = 12.0f;

    private int syncedSpeed;
    private float angle;

    public MetaTileEntityWindRotorHolder(ResourceLocation metaTileEntityId, int tier) {
        super(metaTileEntityId, tier);
    }

    @Override
    public MetaTileEntity createMetaTileEntity(IGregTechTileEntity tileEntity) {
        return new MetaTileEntityWindRotorHolder(metaTileEntityId, getTier());
    }

    @Override
    public MultiblockAbility<IRotorHolder> getAbility() {
        return MultiblockAbility.WIND_ROTOR_HOLDER;
    }

    @Override
    @Nullable
    protected TurbineRotorBehavior getRotorBehavior(ItemStack stack) {
        if (!MetaItems.WIND_ROTOR.isItemEqual(stack) ||
                !AbstractMaterialPartBehavior.getPartMaterial(stack).hasProperty(PropertyKey.ROTOR)) {
            return null;
        }
        return TurbineRotorBehavior.getInstanceFor(stack);
    }

    @Override
    protected boolean checkRotorFaceFree() {
        World world = getWorld();
        EnumFacing front = getFrontFacing();
        if (!front.getAxis().isHorizontal() || !world.provider.hasSkyLight()) return false;

        BlockPos center = getPos().offset(front);
        if (center.getY() - CLEARANCE_RADIUS < 0 || center.getY() + CLEARANCE_RADIUS >= world.getHeight() ||
                !world.isBlockLoaded(center) || !world.canSeeSky(center)) {
            return false;
        }

        EnumFacing sideways = front.rotateY();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int side = -CLEARANCE_RADIUS; side <= CLEARANCE_RADIUS; side++) {
            for (int up = -CLEARANCE_RADIUS; up <= CLEARANCE_RADIUS; up++) {
                pos.setPos(center.getX() + side * sideways.getXOffset(), center.getY() + up,
                        center.getZ() + side * sideways.getZOffset());
                if (!world.isBlockLoaded(pos)) return false;
                IBlockState state = world.getBlockState(pos);
                if (!state.getBlock().isAir(state, world, pos)) return false;
            }
        }
        return true;
    }

    @Override
    protected void updateRotor() {
        int speed = getRotorSpeed();
        int target = 0;
        if (getController() instanceof MetaTileEntityLargeWindTurbine turbine && turbine.canDriveRotor(this)) {
            int height = MathHelper.clamp(getPos().getY(), MIN_WIND_HEIGHT, FULL_WIND_HEIGHT);
            double heightFactor = (height - MIN_WIND_HEIGHT) / (double) (FULL_WIND_HEIGHT - MIN_WIND_HEIGHT);
            double windStrength = heightFactor * (2.0 - heightFactor);
            target = (int) (getMaxRotorHolderSpeed() * windStrength);
        }

        if (!hasRotor()) {
            speed = 0;
        } else if (speed < target) {
            speed = Math.min(speed + ACCELERATION, target);
        } else if (speed > target) {
            speed = Math.max(speed - DECELERATION, target);
        }
        setCurrentSpeed(speed);

        if (speed != syncedSpeed && (speed == 0 || speed == target || getOffsetTimer() % 5 == 0)) {
            this.syncedSpeed = speed;
            writeCustomData(GregtechDataCodes.WIND_ROTOR_SPEED, buf -> buf.writeVarInt(syncedSpeed));
        }
    }

    @Override
    public void update() {
        super.update();
        if (getWorld().isRemote) {
            this.angle = (angle + degreesPerTick()) % 360.0f;
        }
    }

    private float degreesPerTick() {
        return MAX_DEGREES_PER_TICK * syncedSpeed / getMaxRotorHolderSpeed();
    }

    @Override
    public void writeInitialSyncData(PacketBuffer buf) {
        super.writeInitialSyncData(buf);
        buf.writeVarInt(getRotorSpeed());
    }

    @Override
    public void receiveInitialSyncData(PacketBuffer buf) {
        super.receiveInitialSyncData(buf);
        this.syncedSpeed = buf.readVarInt();
    }

    @Override
    public void receiveCustomData(int dataId, PacketBuffer buf) {
        super.receiveCustomData(dataId, buf);
        if (dataId == GregtechDataCodes.WIND_ROTOR_SPEED) {
            this.syncedSpeed = buf.readVarInt();
        }
    }

    @Override
    protected void renderRotor(CCRenderState renderState, Matrix4 translation, IVertexOperation[] pipeline) {
        // The rotor is drawn by the fast renderer so it can rotate independently of the casing.
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void renderMetaTileEntityFast(CCRenderState renderState, Matrix4 translation, float partialTicks) {
        if (hasRotor()) {
            renderState.setBrightness(getWorld(), getPos().offset(getFrontFacing()));
            WindRotorRenderer.render(renderState, translation, getFrontFacing(),
                    angle + partialTicks * degreesPerTick(), getRotorColor());
        }
    }

    @Override
    public AxisAlignedBB getRenderBoundingBox() {
        EnumFacing front = getFrontFacing();
        return new AxisAlignedBB(getPos())
                .grow(front.getAxis() == EnumFacing.Axis.Z ? CLEARANCE_RADIUS : 0, CLEARANCE_RADIUS,
                        front.getAxis() == EnumFacing.Axis.X ? CLEARANCE_RADIUS : 0)
                .expand(front.getXOffset(), 0, front.getZOffset());
    }
}
