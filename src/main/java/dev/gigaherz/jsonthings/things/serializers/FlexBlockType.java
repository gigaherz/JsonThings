package dev.gigaherz.jsonthings.things.serializers;

import com.google.gson.JsonObject;
import dev.gigaherz.jsonthings.things.IFlexBlock;
import dev.gigaherz.jsonthings.things.ThingRegistries;
import dev.gigaherz.jsonthings.things.blocks.*;
import dev.gigaherz.jsonthings.things.parsers.ThingParseException;
import dev.gigaherz.jsonthings.util.Utils;
import dev.gigaherz.jsonthings.util.parse.JParse;
import dev.gigaherz.jsonthings.util.parse.value.Any;
import dev.gigaherz.jsonthings.util.parse.value.ObjValue;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.TagKey;
import net.minecraft.util.ARGB;
import net.minecraft.util.ColorRGBA;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.random.WeightedList;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.grower.TreeGrower;
import net.minecraft.world.level.block.sounds.AmbientLeavesBlockSoundPlayer;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.block.state.properties.WoodType;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.material.FlowingFluid;
import org.apache.commons.lang3.mutable.MutableFloat;
import org.apache.commons.lang3.mutable.MutableInt;
import org.apache.commons.lang3.mutable.MutableObject;
import org.jspecify.annotations.Nullable;

import java.util.*;
import java.util.function.Consumer;
import java.util.function.Supplier;

public class FlexBlockType<T extends Block & IFlexBlock>
{

    public static final FlexBlockType<FlexBlock> PLAIN = register("plain", _ -> FlexBlock::new, DefaultTypeProperties.builder());

    public static final FlexBlockType<FlexFallingBlock> FALLING = register("falling",
            data -> {
                MutableObject<ColorRGBA> dustColor = new MutableObject<>(new ColorRGBA(-1));
                JParse.begin(data)
                        .ifKey("dust_color", val -> val
                                .ifInteger(num -> num.handle(color -> dustColor.setValue(new ColorRGBA(color))))
                                .ifObj(num -> num.map((JsonObject obj) -> {
                                    var r = GsonHelper.getAsInt(obj, "r");
                                    var g = GsonHelper.getAsInt(obj, "g");
                                    var b = GsonHelper.getAsInt(obj, "b");
                                    var a = GsonHelper.getAsInt(obj, "a", 255);
                                    return new ColorRGBA(ARGB.color(a,r,g,b));
                                }).handle(dustColor::setValue))
                                .typeError()
                        );
                var color = dustColor.get();
                return (props, builder) -> new FlexFallingBlock(props, builder, color);
            },
            DefaultTypeProperties.builder());

    public static final FlexBlockType<FlexSaplingBlock> SAPLING = register("sapling",
            data -> (props, builder) -> {
                var normalTrees = getTreeFeatures(JParse.begin(data),"tree_feature", false);
                var megaTrees = getTreeFeatures(JParse.begin(data),"mega_tree_feature", true);
                var flowerTrees = getTreeFeatures(JParse.begin(data),"flower_tree_feature", true);
                var unwrapped = normalTrees.unwrap();
                var treeGrower = new TreeGrower(builder.getRegistryName().toString(), normalTrees, megaTrees, flowerTrees, !unwrapped.isEmpty() ? unwrapped.getFirst().value() : null);
                return new FlexSaplingBlock(props, builder, treeGrower);
            },
            DefaultTypeProperties.builder().defaultTicksRandomly(true).stockProperties(FlexSaplingBlock.STAGE));

    public static WeightedList<ResourceKey<Feature>> getTreeFeatures(ObjValue objValue, String keyName, boolean optional)
    {
        var trees = WeightedList.<ResourceKey<Feature>>builder();
        Consumer<Any> anyConsumer = tree -> tree
                .ifString(str -> str.map(Identifier::parse).map(featureId -> ResourceKey.create(Registries.FEATURE, featureId)).handle(trees::add))
                .ifArray(array -> array.forEach((index, any) -> any
                        .ifString(str -> str.map(Identifier::parse).map(featureId -> ResourceKey.create(Registries.FEATURE, featureId)).handle(trees::add))
                        .ifObj(obj -> {
                            var featureId = ResourceKey.create(Registries.FEATURE, Identifier.parse(GsonHelper.getAsString(obj.getAsJsonObject(), "id")));
                            trees.add(featureId, GsonHelper.getAsInt(obj.getAsJsonObject(), "weight"));
                        })
                        .typeError()
                ))
                .typeError();
        if (optional)
            objValue.ifKey(keyName, anyConsumer);
        else
            objValue.key(keyName, anyConsumer);
        return trees.build();
    }

    public static final FlexBlockType<FlexDirectionalBlock> DIRECTIONAL = register("directional",
            _ -> FlexDirectionalBlock::new,
            DefaultTypeProperties.builder().stockProperties(DirectionalBlock.FACING));

    public static final FlexBlockType<FlexHorizontalDirectionalBlock> HORIZONTAL_DIRECTIONAL = register("horizontal_directional",
            _ -> FlexHorizontalDirectionalBlock::new,
            DefaultTypeProperties.builder().stockProperties(HorizontalDirectionalBlock.FACING));

    public static final FlexBlockType<FlexRotatedPillarBlock> ROTATED_PILLAR = register("rotated_pillar",
            _ -> FlexRotatedPillarBlock::new,
            DefaultTypeProperties.builder().stockProperties(RotatedPillarBlock.AXIS));

    public static final FlexBlockType<FlexSlabBlock> SLAB = register("slab",
            _ -> FlexSlabBlock::new,
            DefaultTypeProperties.builder().stockProperties(SlabBlock.TYPE, SlabBlock.WATERLOGGED));

    public static final FlexBlockType<FlexStairsBlock> STAIRS = register("stairs",
            _ -> FlexStairsBlock::new,
            DefaultTypeProperties.builder().stockProperties(StairBlock.FACING, StairBlock.HALF, StairBlock.SHAPE, StairBlock.WATERLOGGED));

    public static final FlexBlockType<FlexWallBlock> WALL = register("wall",
            _ -> FlexWallBlock::new,
            DefaultTypeProperties.builder().stockProperties(WallBlock.UP, WallBlock.EAST, WallBlock.NORTH, WallBlock.SOUTH, WallBlock.WEST, WallBlock.WATERLOGGED));

    public static final FlexBlockType<FlexFenceBlock> FENCE = register("fence",
            _ -> FlexFenceBlock::new,
            DefaultTypeProperties.builder().stockProperties(FenceBlock.NORTH, FenceBlock.EAST, FenceBlock.SOUTH, FenceBlock.WEST, FenceBlock.WATERLOGGED));

    public static final FlexBlockType<FlexFenceGateBlock> FENCE_GATE = register("fence_gate", data -> {
        var blockSetType = new MutableObject<Identifier>();
        JParse.begin(data)
                .key("wood_type", any -> any.string().map(Identifier::parse).handle(blockSetType::setValue));
        var woodTypeName = blockSetType.get().toString();
        return (props, builder) -> {
            var woodType = WoodType.values().filter(w -> Objects.equals(w.name(),woodTypeName)).findFirst().orElseThrow();
            return new FlexFenceGateBlock(props, builder, woodType);
        };
    }, DefaultTypeProperties.builder().stockProperties(FenceGateBlock.FACING, FenceGateBlock.OPEN, FenceGateBlock.POWERED, FenceGateBlock.IN_WALL));

    public static final FlexBlockType<FlexLeavesBlock> LEAVES = register("leaves", data -> {
        var leafChance = new MutableFloat(0);
        var soundPlayer = new MutableObject<Supplier<AmbientLeavesBlockSoundPlayer>>(AmbientLeavesBlockSoundPlayer::noAmbientSound);
        JParse.begin(data)
                .ifKey("leaf_chance", any -> any.floatValue().handle(leafChance::setValue))
                .ifKey("ambient_sound", obj -> soundPlayer.setValue(() -> parseSoundPlayer(obj)));
        return (props, builder) -> new FlexLeavesBlock(props, builder, leafChance.floatValue(), soundPlayer.get().get(), null /* TODO: the actual leaf particles! */);
    }, DefaultTypeProperties.builder().defaultSeeThrough(true).stockProperties(LeavesBlock.DISTANCE, LeavesBlock.PERSISTENT, LeavesBlock.WATERLOGGED));

    private static AmbientLeavesBlockSoundPlayer parseSoundPlayer(Any obj)
    {
        var ambientSound = new MutableObject<Identifier>();
        var chance = new MutableInt(300);
        var satisfyingBlocks = new MutableObject<@Nullable Identifier>();
        var nearbySatisfyingBlocksRequired = new MutableInt(1);
        var nearbySameLeavesRequired = new MutableInt(3);
        obj.obj()
                .key("sound", any -> any.string().map(Identifier::parse).handle(ambientSound::setValue))
                .ifKey("chance", any -> any.intValue().min(1).handle(chance::setValue))
                .ifKey("satisfying_blocks", any -> any.string().map(Identifier::parse).handle(satisfyingBlocks::setValue))
                .ifKey("nearby_satisfying_blocks_required", any -> any.intValue().min(0).handle(nearbySatisfyingBlocksRequired::setValue))
                .ifKey("nearby_same_leaves_required", any -> any.intValue().min(0).handle(nearbySameLeavesRequired::setValue));
        return new AmbientLeavesBlockSoundPlayer(Optional.of(ambientSound.get())
                .flatMap(BuiltInRegistries.SOUND_EVENT::get), chance.intValue(), Optional.ofNullable(satisfyingBlocks.get())
                .map(id -> TagKey.create(Registries.BLOCK, id)), nearbySatisfyingBlocksRequired.intValue(), nearbySameLeavesRequired.intValue());
    }

    public static final FlexBlockType<FlexDoorBlock> DOOR = register("door", data -> {
        var blockSetType = new MutableObject<Identifier>();
        JParse.begin(data)
                .key("block_set_type", any -> any.string().map(Identifier::parse).handle(blockSetType::setValue));
        var woodTypeName = blockSetType.get().toString();
        return (props, builder) -> {
            var woodType = BlockSetType.values().filter(w -> Objects.equals(w.name(),woodTypeName)).findFirst()
                    .orElseThrow(() -> new ThingParseException("Block set type not found: " + woodTypeName));
            return new FlexDoorBlock(props, builder, woodType);
        };
    }, DefaultTypeProperties.builder().defaultSeeThrough(true).stockProperties(DoorBlock.HALF, DoorBlock.FACING, DoorBlock.OPEN, DoorBlock.HINGE, DoorBlock.POWERED));

    public static final FlexBlockType<FlexTrapdoorBlock> TRAPDOOR = register("trapdoor", data -> {
        var blockSetType = new MutableObject<Identifier>();
        JParse.begin(data)
            .key("block_set_type", any -> any.string().map(Identifier::parse).handle(blockSetType::setValue));
        var woodTypeName = blockSetType.get().toString();
        return (props, builder) -> {
            var woodType = BlockSetType.values().filter(w -> Objects.equals(w.name(),woodTypeName)).findFirst().orElseThrow();
            return new FlexTrapdoorBlock(props, builder, woodType);
        };
    }, DefaultTypeProperties.builder().defaultSeeThrough(true).stockProperties(TrapDoorBlock.FACING, TrapDoorBlock.OPEN, TrapDoorBlock.HALF, TrapDoorBlock.POWERED, TrapDoorBlock.WATERLOGGED));

    public static final FlexBlockType<FlexLiquidBlock> LIQUID = register("liquid", data -> {
        var extras = JParse.begin(data);
        var fluid = new MutableObject<Identifier>();
        extras.key("fluid", any -> any.string().map(Identifier::parse).handle(fluid::setValue));
        return (props, builder) -> {
            var fluidName = fluid.get() != null ? fluid.get() : builder.getRegistryName();
            var fluidObj = Utils.getOrCrash(BuiltInRegistries.FLUID, fluidName);
            if (!(fluidObj instanceof FlowingFluid flowingFluid))
                throw new RuntimeException("LiquidBlock requires a flowing fluid");
            return new FlexLiquidBlock(props.liquid(), builder, flowingFluid);
        };
    }, DefaultTypeProperties.builder().defaultSeeThrough(true).stockProperties(LiquidBlock.LEVEL));

    public static void init()
    {
        /* do nothing */
    }

    public static <T extends Block & IFlexBlock> FlexBlockType<T> register(String name, IBlockSerializer<T> factory, DefaultTypeProperties defaults)
    {
        return Registry.register(ThingRegistries.BLOCK_TYPE, name, new FlexBlockType<>(factory, defaults));
    }

    private final IBlockSerializer<T> factory;
    private final DefaultTypeProperties defaults;

    private FlexBlockType(IBlockSerializer<T> factory, DefaultTypeProperties defaults)
    {
        this.factory = factory;
        this.defaults = defaults;
    }

    public IBlockFactory<T> getFactory(JsonObject data)
    {
        return factory.createFactory(data);
    }

    public DefaultTypeProperties getDefaults()
    {
        return defaults;
    }

    public String toString()
    {
        return "BlockType{" + ThingRegistries.BLOCK_TYPE.getKey(this) + "}";
    }

    public static final class DefaultTypeProperties
    {
        public static DefaultTypeProperties builder() { return new DefaultTypeProperties(); }

        private boolean defaultSeeThrough = false;
        private boolean defaultIgnitedByLava = false;
        private boolean defaultReplaceable = false;
        private boolean defaultTicksRandomly = false;
        private Property<?>[] stockProperties;

        private DefaultTypeProperties()
        {
        }

        public List<Property<?>> getStockProperties()
        {
            return stockProperties != null ? Arrays.asList(stockProperties) : Collections.emptyList();
        }

        public boolean isDefaultSeeThrough()
        {
            return defaultSeeThrough;
        }

        public boolean isDefaultIgnitedByLava()
        {
            return defaultIgnitedByLava;
        }

        public boolean isDefaultReplaceable()
        {
            return defaultReplaceable;
        }

        public boolean isDefaultTicksRandomly()
        {
            return defaultTicksRandomly;
        }

        public DefaultTypeProperties defaultSeeThrough(boolean defaultSeeThrough)
        {
            this.defaultSeeThrough = defaultSeeThrough;
            return this;
        }

        public DefaultTypeProperties defaultIgnitedByLava(boolean defaultIgnitedByLava)
        {
            this.defaultIgnitedByLava = defaultIgnitedByLava;
            return this;
        }

        public DefaultTypeProperties defaultReplaceable(boolean defaultReplaceable)
        {
            this.defaultReplaceable = defaultReplaceable;
            return this;
        }

        public DefaultTypeProperties defaultTicksRandomly(boolean defaultTicksRandomly)
        {
            this.defaultTicksRandomly = defaultTicksRandomly;
            return this;
        }

        public DefaultTypeProperties stockProperties(Property<?>... stockProperties)
        {
            this.stockProperties = stockProperties;
            return this;
        }
    }
}
