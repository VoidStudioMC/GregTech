package gregtech.common.metatileentities.multi.electric.generator;

import gregtech.api.GTValues;
import gregtech.api.capability.GregtechDataCodes;
import gregtech.api.capability.GregtechTileCapabilities;
import gregtech.api.capability.IControllable;
import gregtech.api.capability.IEnergyContainer;
import gregtech.api.metatileentity.ITieredMetaTileEntity;
import gregtech.api.metatileentity.MetaTileEntity;
import gregtech.api.metatileentity.interfaces.IGregTechTileEntity;
import gregtech.api.metatileentity.multiblock.IMultiblockPart;
import gregtech.api.metatileentity.multiblock.MultiblockAbility;
import gregtech.api.metatileentity.multiblock.MultiblockWithDisplayBase;
import gregtech.api.metatileentity.multiblock.ui.MultiblockUIBuilder;
import gregtech.api.pattern.BlockPattern;
import gregtech.api.pattern.FactoryBlockPattern;
import gregtech.api.pattern.PatternMatchContext;
import gregtech.api.util.KeyUtil;
import gregtech.api.util.RelativeDirection;
import gregtech.client.renderer.ICubeRenderer;
import gregtech.client.renderer.texture.Textures;
import gregtech.common.blocks.BlockMetalCasing;
import gregtech.common.blocks.BlockTurbineCasing;
import gregtech.common.blocks.MetaBlocks;
import gregtech.common.metatileentities.MetaTileEntities;
import gregtech.common.metatileentities.multi.multiblockpart.MetaTileEntityWindRotorHolder;

import net.minecraft.client.resources.I18n;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.PacketBuffer;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.text.TextFormatting;
import net.minecraft.world.World;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import codechicken.lib.render.CCRenderState;
import codechicken.lib.render.pipeline.IVertexOperation;
import codechicken.lib.vec.Matrix4;
import com.cleanroommc.modularui.api.drawable.IKey;
import org.jetbrains.annotations.Nullable;

import java.util.List;

import static gregtech.common.metatileentities.multi.multiblockpart.MetaTileEntityWindRotorHolder.FULL_WIND_HEIGHT;
import static gregtech.common.metatileentities.multi.multiblockpart.MetaTileEntityWindRotorHolder.MIN_WIND_HEIGHT;

public class MetaTileEntityLargeWindTurbine extends MultiblockWithDisplayBase
                                            implements ITieredMetaTileEntity, IControllable {

    private static final int NEUTRONIUM_ROTOR_POWER = 400;
    private static final double MAX_OUTPUT_AMPS = 0.75;
    private static final int TICKS_PER_DAMAGE = 20;

    private MetaTileEntityWindRotorHolder rotorHolder;
    private IEnergyContainer energyOutput;
    private boolean workingEnabled = true;
    private boolean active;
    private long producedEUt;
    private int producingTicks;

    public MetaTileEntityLargeWindTurbine(ResourceLocation metaTileEntityId) {
        super(metaTileEntityId);
    }

    @Override
    public MetaTileEntity createMetaTileEntity(IGregTechTileEntity tileEntity) {
        return new MetaTileEntityLargeWindTurbine(metaTileEntityId);
    }

    @Override
    public int getTier() {
        return GTValues.EV;
    }

    @Override
    protected BlockPattern createStructurePattern() {
        return FactoryBlockPattern.start(RelativeDirection.RIGHT, RelativeDirection.DOWN, RelativeDirection.BACK)
                .aisle("CCC", "CCC", "COC")
                .aisle("CCC", "CGC", "CGC")
                .aisle("CCC", "CRC", "CSC")
                .where('C', states(MetaBlocks.METAL_CASING.getState(BlockMetalCasing.MetalCasingType.TITANIUM_STABLE)))
                .where('G',
                        states(MetaBlocks.TURBINE_CASING
                                .getState(BlockTurbineCasing.TurbineCasingType.TITANIUM_GEARBOX)))
                .where('R', metaTileEntities(MetaTileEntities.WIND_ROTOR_HOLDER)
                        .addTooltips("gregtech.multiblock.wind_turbine.rotor_facing"))
                .where('S', selfPredicate())
                .where('O', metaTileEntities(MultiblockAbility.REGISTRY.get(MultiblockAbility.OUTPUT_ENERGY).stream()
                        .filter(mte -> mte instanceof ITieredMetaTileEntity tiered && tiered.getTier() >= getTier())
                        .toArray(MetaTileEntity[]::new)))
                .build();
    }

    @Override
    protected void formStructure(PatternMatchContext context) {
        super.formStructure(context);
        this.rotorHolder = (MetaTileEntityWindRotorHolder) getAbilities(MultiblockAbility.WIND_ROTOR_HOLDER).get(0);
        this.energyOutput = getAbilities(MultiblockAbility.OUTPUT_ENERGY).get(0);
    }

    @Override
    public void invalidateStructure() {
        super.invalidateStructure();
        this.rotorHolder = null;
        this.energyOutput = null;
        setProduction(0);
    }

    public boolean canDriveRotor(MetaTileEntityWindRotorHolder holder) {
        return holder != null && rotorHolder == holder && isWorkingEnabled() &&
                holder.hasRotor() && holder.getFrontFacing() == getFrontFacing() && holder.isFrontFaceFree() &&
                holder.getPos().getY() > MIN_WIND_HEIGHT;
    }

    @Override
    protected void updateFormedValid() {
        long produced = 0;
        if (canDriveRotor(rotorHolder) && energyOutput.getEnergyStored() < energyOutput.getEnergyCapacity()) {
            long ratedOutput = energyOutput.getOutputVoltage() * energyOutput.getOutputAmperage();
            long rotorOutput = calculateProduction();
            if (rotorOutput > 0 && ratedOutput > 0) {
                produced = energyOutput.addEnergy(Math.min(rotorOutput, ratedOutput));
            }
            if (produced > 0) {
                if (++this.producingTicks == TICKS_PER_DAMAGE) {
                    this.producingTicks = 0;
                    rotorHolder.damageRotor(1);
                }
                markDirty();
            }
        }
        setProduction(produced);
    }

    private long calculateProduction() {
        double rotorStrength = MathHelper.clamp(rotorHolder.getRotorPower() / (double) NEUTRONIUM_ROTOR_POWER, 0.0,
                1.0);
        int holderTier = rotorHolder.getTier();
        double evOutput = GTValues.V[GTValues.EV] * MAX_OUTPUT_AMPS * (0.75 + 0.25 * rotorStrength);
        double tierMultiplier = Math.pow(2.75 + 1.25 * rotorStrength, holderTier - GTValues.EV);
        long holderLimit = (long) (GTValues.V[holderTier] * MAX_OUTPUT_AMPS);
        long peak = Math.min(holderLimit, (long) (evOutput * tierMultiplier));
        int maxSpeed = rotorHolder.getMaxRotorHolderSpeed();
        long speed = MathHelper.clamp(rotorHolder.getRotorSpeed(), 0, maxSpeed);
        return peak * speed / maxSpeed;
    }

    private void setProduction(long output) {
        this.producedEUt = output;
        boolean producing = output > 0;
        if (this.active != producing) {
            this.active = producing;
            writeCustomData(GregtechDataCodes.WORKABLE_ACTIVE, buf -> buf.writeBoolean(producing));
        }
    }

    @Override
    public boolean allowsExtendedFacing() {
        return false;
    }

    @Override
    public boolean hasMaintenanceMechanics() {
        return false;
    }

    @Override
    public boolean shouldShowVoidingModeButton() {
        return false;
    }

    @Override
    public boolean isActive() {
        return this.active;
    }

    @Override
    public boolean isWorkingEnabled() {
        return this.workingEnabled;
    }

    @Override
    public void setWorkingEnabled(boolean workingEnabled) {
        if (this.workingEnabled == workingEnabled) return;
        this.workingEnabled = workingEnabled;
        if (!workingEnabled) setProduction(0);
        markDirty();
        writeCustomData(GregtechDataCodes.WORKING_ENABLED, buf -> buf.writeBoolean(workingEnabled));
    }

    @Override
    public <T> T getCapability(Capability<T> capability, EnumFacing side) {
        if (capability == GregtechTileCapabilities.CAPABILITY_CONTROLLABLE) {
            return GregtechTileCapabilities.CAPABILITY_CONTROLLABLE.cast(this);
        }
        return super.getCapability(capability, side);
    }

    @Override
    protected void configureDisplayText(MultiblockUIBuilder builder) {
        builder.setWorkingStatus(isWorkingEnabled(), isActive())
                .addCustom((list, syncer) -> {
                    if (!isStructureFormed()) return;

                    int height = syncer.syncInt(() -> rotorHolder.getPos().getY());
                    IKey output = KeyUtil.number(TextFormatting.AQUA, syncer.syncLong(producedEUt), " EU/t");
                    list.add(KeyUtil.lang(TextFormatting.GRAY, "gregtech.multiblock.wind_turbine.height", height));
                    list.add(KeyUtil.lang(TextFormatting.GRAY, "gregtech.multiblock.wind_turbine.output", output));
                    if (!syncer.syncBoolean(() -> rotorHolder.hasRotor())) {
                        list.add(KeyUtil.lang(TextFormatting.YELLOW, "gregtech.multiblock.wind_turbine.no_rotor"));
                        return;
                    }
                    int durability = syncer.syncInt(() -> rotorHolder.getRotorDurabilityPercent());
                    list.add(KeyUtil.lang(TextFormatting.GRAY, "gregtech.multiblock.wind_turbine.durability",
                            KeyUtil.number(TextFormatting.AQUA, durability, "%")));
                    if (!syncer.syncBoolean(() -> rotorHolder.getFrontFacing() == getFrontFacing())) {
                        list.add(KeyUtil.lang(TextFormatting.YELLOW, "gregtech.multiblock.wind_turbine.rotor_facing"));
                    } else if (height <= MIN_WIND_HEIGHT ||
                            !syncer.syncBoolean(() -> rotorHolder.isFrontFaceFree())) {
                                list.add(KeyUtil.lang(TextFormatting.YELLOW,
                                        "gregtech.multiblock.wind_turbine.no_wind"));
                            }
                })
                .addWorkingStatusLine();
    }

    @Override
    public void addInformation(ItemStack stack, @Nullable World world, List<String> tooltip, boolean advanced) {
        super.addInformation(stack, world, tooltip, advanced);
        tooltip.add(I18n.format("gregtech.multiblock.wind_turbine.description"));
        tooltip.add(I18n.format("gregtech.multiblock.wind_turbine.height_range", MIN_WIND_HEIGHT, FULL_WIND_HEIGHT));
        tooltip.add(I18n.format("gregtech.multiblock.wind_turbine.output_limit"));
    }

    @Override
    @SideOnly(Side.CLIENT)
    public ICubeRenderer getBaseTexture(IMultiblockPart sourcePart) {
        return Textures.STABLE_TITANIUM_CASING;
    }

    @Override
    @SideOnly(Side.CLIENT)
    protected ICubeRenderer getFrontOverlay() {
        return Textures.LARGE_GAS_TURBINE_OVERLAY;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void renderMetaTileEntity(CCRenderState renderState, Matrix4 translation, IVertexOperation[] pipeline) {
        super.renderMetaTileEntity(renderState, translation, pipeline);
        getFrontOverlay().renderOrientedState(renderState, translation, pipeline, getFrontFacing(),
                isActive(), isWorkingEnabled());
    }

    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound data) {
        super.writeToNBT(data);
        data.setBoolean("WorkingEnabled", workingEnabled);
        data.setInteger("ProducingTicks", producingTicks);
        return data;
    }

    @Override
    public void readFromNBT(NBTTagCompound data) {
        super.readFromNBT(data);
        this.workingEnabled = !data.hasKey("WorkingEnabled") || data.getBoolean("WorkingEnabled");
        this.producingTicks = data.getInteger("ProducingTicks");
    }

    @Override
    public void writeInitialSyncData(PacketBuffer buf) {
        super.writeInitialSyncData(buf);
        buf.writeBoolean(workingEnabled);
        buf.writeBoolean(active);
    }

    @Override
    public void receiveInitialSyncData(PacketBuffer buf) {
        super.receiveInitialSyncData(buf);
        this.workingEnabled = buf.readBoolean();
        this.active = buf.readBoolean();
    }

    @Override
    public void receiveCustomData(int dataId, PacketBuffer buf) {
        super.receiveCustomData(dataId, buf);
        if (dataId == GregtechDataCodes.WORKABLE_ACTIVE) {
            this.active = buf.readBoolean();
            scheduleRenderUpdate();
        } else if (dataId == GregtechDataCodes.WORKING_ENABLED) {
            this.workingEnabled = buf.readBoolean();
            scheduleRenderUpdate();
        }
    }
}
