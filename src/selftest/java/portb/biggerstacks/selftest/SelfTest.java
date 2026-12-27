package portb.biggerstacks.selftest;

import com.mojang.authlib.GameProfile;
import io.netty.buffer.Unpooled;
import java.lang.reflect.Method;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.entity.npc.ClientSideMerchant;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.FurnaceMenu;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemStackHandler;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import portb.biggerstacks.config.ServerConfig;
import portb.biggerstacks.config.StackSizeRules;
import portb.biggerstacks.longstack.LongAmounts;
import portb.biggerstacks.longstack.LongStacks;
import portb.biggerstacks.longstack.LongTemplates;
import portb.biggerstacks.longstack.StackSizes;
import portb.biggerstacks.util.SlotLimitHelper;
import portb.configlib.ConfigLib;
import portb.configlib.template.ConfigTemplate;
import portb.configlib.template.TemplateOptions;
import portb.configlib.xml.RuleSet;

/**
 * On a dedicated server: runs once it is up, logs one line per check and stops it.
 * On a client: see {@link ClientTest}. With -Dbiggerstacks.selftest.multiplayer on both, the client checks a server.
 */
@Mod("biggerstacks_selftest")
public final class SelfTest {
    static final Logger LOGGER = LoggerFactory.getLogger("SelfTest");
    static final long W = LongStacks.WINDOW;
    static final long MAX = Long.MAX_VALUE;
    static final long BIG = 10_000_000_000_003L;
    static final Item[] ITEMS = {Items.STONE, Items.DIRT, Items.SAND, Items.GRAVEL, Items.OAK_LOG, Items.COBBLESTONE, Items.DIAMOND, Items.COAL};
    static final long[] AMOUNTS = {64, 1500, 2_500_000, 3_000_000_000L, 5_430_000_000_000L, 7_000_000_000_000_000L, Long.MAX_VALUE, 1L << 40};
    private static int failed;
    private static int passed;

    private static final String RULES = "<ruleset>"
            + "<rule stacksize=\"5000000000\"><condition>id = minecraft:iron_ingot</condition></rule>"
            + "<rule stacksize=\"1000\"><condition>id = minecraft:gold_ingot</condition></rule>"
            + "<rule stacksize=\"2^40\"><condition>id = minecraft:copper_ingot</condition></rule>"
            + "<rule stacksize=\"9223372036854775807\"><condition>stacksize gt 1</condition></rule>"
            + "</ruleset>";

    public SelfTest() {
        if (FMLEnvironment.dist.isClient()) {
            MinecraftForge.EVENT_BUS.register(new ClientHook());
        } else if (System.getProperty("biggerstacks.selftest.multiplayer") != null) {
            MinecraftForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedInEvent event) -> fillInventory(event.getEntity()));
        } else {
            MinecraftForge.EVENT_BUS.addListener(this::run);
        }
    }

    /** Created late, as the client does not exist yet when mods are constructed. */
    public static final class ClientHook {
        private ClientTest test;

        @SubscribeEvent
        public void tick(TickEvent.ClientTickEvent event) {
            if (test == null) {
                test = new ClientTest();
            }
            test.tick(event);
        }
    }

    static void check(String what, Object expected, Object actual) {
        if (expected.equals(actual)) {
            passed++;
            LOGGER.info("ok   {} = {}", what, actual);
        } else {
            failed++;
            LOGGER.error("FAIL {}: expected {} but was {}", what, expected, actual);
        }
    }

    static void fillInventory(Player player) {
        player.getInventory().clearContent();
        for (int i = 0; i < ITEMS.length; i++) {
            player.getInventory().setItem(i, of(new ItemStack(ITEMS[i]), AMOUNTS[i]));
        }
    }

    static ItemStack dirt(long total) {
        return of(new ItemStack(Items.DIRT), total);
    }

    static ItemStack of(ItemStack one, long total) {
        LongStacks.setTotal(one, total);
        return one;
    }

    static long total(ItemStack stack) {
        return LongStacks.total(stack);
    }

    static long sum(Container... containers) {
        long sum = 0;
        for (Container container : containers) {
            for (int i = 0; i < container.getContainerSize(); i++) {
                sum += total(container.getItem(i));
            }
        }
        return sum;
    }

    private void run(ServerStartedEvent event) {
        ServerLevel level = event.getServer().overworld();
        if (Boolean.getBoolean("biggerstacks.selftest.addons")) {
            step(() -> rules(level));
            step(() -> AddonTest.run(level, new BlockPos(level.getSharedSpawnPos().getX() + 8, 200, level.getSharedSpawnPos().getZ())));
            if (System.getProperty("biggerstacks.selftest.shard", "0").startsWith("0")) {
                step(() -> SharingTest.factories(level, new BlockPos(level.getSharedSpawnPos().getX() + 8, 200, level.getSharedSpawnPos().getZ())));
            }
            step(() -> AddonTest.astral(level, new BlockPos(level.getSharedSpawnPos().getX() + 8, 200, level.getSharedSpawnPos().getZ())));
            finish(event.getServer());
            return;
        }
        for (Section section : List.<Section>of(this::rules, this::stacks, this::menus, this::handlers, this::world, this::mods, CraftingTest::run, SortModsTest::run, SortGuardTest::run, MachineTest::run)) {
            try {
                section.run(level);
            } catch (Throwable problem) {
                failed++;
                LOGGER.error("FAIL section", problem);
            }
        }
        if (!ModList.get().isLoaded("ae2")) {
            finish(event.getServer());
            return;
        }
        InterfaceTest test = new InterfaceTest(level);
        step(test::alone);
        after(event.getServer(), 60, test::connect, () -> after(event.getServer(), 200, test::stocked,
                () -> after(event.getServer(), 200, test::emptied, () -> craft(event.getServer(), level))));
    }

    private void craft(MinecraftServer server, ServerLevel level) {
        if (!ModList.get().isLoaded("mekanism")) {
            finish(server);
            return;
        }
        CraftTest test = new CraftTest(level);
        step(test::build);
        after(server, 60, test::order, () -> after(server, 60, test::submit, () -> after(server, 500, test::look,
                () -> after(server, 1, test::crush, () -> after(server, 60, test::done, () -> finish(server))))));
    }

    private interface Step {
        void run() throws Exception;
    }

    private static void step(Step step) {
        try {
            step.run();
        } catch (Throwable problem) {
            failed++;
            LOGGER.error("FAIL section", problem);
        }
    }

    /** Lets the server run for a while before the next step. */
    private static void after(MinecraftServer server, int ticks, Step step, Runnable next) {
        MinecraftForge.EVENT_BUS.register(new Object() {
            private int left = ticks;

            @SubscribeEvent
            public void tick(TickEvent.ServerTickEvent event) {
                if (event.phase == TickEvent.Phase.END && --left == 0) {
                    MinecraftForge.EVENT_BUS.unregister(this);
                    step(step);
                    next.run();
                }
            }
        });
    }

    private static void finish(MinecraftServer server) {
        LOGGER.info("SELFTEST {} passed, {} failed", passed, failed);
        server.halt(false);
    }

    private interface Section {
        void run(ServerLevel level) throws Exception;
    }

    private void rules(ServerLevel level) {
        RuleSet rules = ConfigLib.parseRuleset(RULES);
        // The way a client gets them.
        rules = RuleSet.fromBytes(rules.toBytes());
        StackSizeRules.setRuleSet(rules);
        check("visible maximum", (int) W, StackSizeRules.getMaxStackSize());
        check("slot limit scaling", (int) W, SlotLimitHelper.scaleSlotLimit(64));
        check("dirt limit", MAX, LongStacks.limit(new ItemStack(Items.DIRT)));
        check("dirt max stack size", (int) W, new ItemStack(Items.DIRT).getMaxStackSize());
        check("iron limit", 5_000_000_000L, LongStacks.limit(new ItemStack(Items.IRON_INGOT)));
        check("copper limit", 1L << 40, LongStacks.limit(new ItemStack(Items.COPPER_INGOT)));
        check("gold limit", 1000L, LongStacks.limit(new ItemStack(Items.GOLD_INGOT)));
        check("sword limit", 1L, LongStacks.limit(new ItemStack(Items.IRON_SWORD)));

        check("2^62", 1L << 62, LongAmounts.parse("2^62").getAsLong());
        check("2^63", MAX, LongAmounts.parse("2^63").getAsLong());
        check("1,000", 1000L, LongAmounts.parse("1,000").getAsLong());
        check("0 is no amount", false, LongAmounts.parse("0").isPresent());
        check("2^ is no amount", false, LongAmounts.parse("2^").isPresent());

        long[] counts = {999, 1000, 1500, 9_999, 54_321, 999_999, 1_000_000, 3_000_000_000L, W, 99_999_999_999_999_999L, 999_999_999_999_999_999L, MAX};
        check("short counts", "[999, 1K, 1.5K, 9.9K, 54K, 999K, 1M, 3G, 1G, 99P, 999P, 9.2E]",
                java.util.Arrays.stream(counts).mapToObj(LongAmounts::shorten).toList().toString());

        ConfigTemplate template = ConfigTemplate.generateTemplate(StackSizes.templateOptions(MAX, 16, 1L << 33));
        String xml = LongTemplates.toXML(template);
        LOGGER.info("quicksetup file:\n{}", xml);
        TemplateOptions read = LongTemplates.readParameters(xml);
        check("template normal", MAX, StackSizes.decode(read.getNormalStackLimit()));
        check("template potions", 16L, StackSizes.decode(read.getPotionStackLimit()));
        check("template books", 1L << 33, StackSizes.decode(read.getEnchBookLimit()));
        check("template rules", 3, ConfigLib.parseRuleset(xml).getRuleList().size());
    }

    private void stacks(ServerLevel level) {
        ItemStack stack = dirt(BIG);
        check("count shows the window", (int) W, stack.getCount());
        stack.setCount(stack.getCount() - 1);
        check("setCount(getCount() - 1)", BIG - 1, total(stack));
        stack.shrink(3);
        stack.grow(4);
        check("shrink and grow", BIG, total(stack));
        ItemStack part = stack.split(64);
        check("split part", 64L, total(part));
        check("split rest", BIG - 64, total(stack));
        stack.setCount(0);
        check("setCount(0) only empties the window", BIG - 64 - W, total(stack));
        LongStacks.setTotal(stack, 3);
        check("back to int", 3L, total(stack));

        check("copy has the window only", W, total(dirt(BIG).copy()));
        check("copyWithCount", 5L, total(dirt(BIG).copyWithCount(5)));
        ItemStack near = dirt(MAX - 1);
        near.grow(5);
        check("saturates at Long.MAX_VALUE", MAX, total(near));

        ItemStack saved = ItemStack.of(dirt(MAX).save(new CompoundTag()));
        check("saved and loaded", MAX, total(saved));
        check("saved small", 100_000L, total(ItemStack.of(dirt(100_000).save(new CompoundTag()))));
        FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
        buffer.writeItem(dirt(BIG)).writeItem(ItemStack.EMPTY).writeItem(dirt(7));
        check("sent and received", BIG, total(buffer.readItem()));
        check("empty stack received", true, buffer.readItem().isEmpty());
        check("small stack received", 7L, total(buffer.readItem()));
        // Stacks from before the limit was lowered are still there, and the client has to know.
        buffer.writeItem(of(new ItemStack(Items.IRON_INGOT), 8_000_000_000L));
        check("a stack over its limit received", 8_000_000_000L, total(buffer.readItem()));
        check("nothing left in the packet", 0, buffer.readableBytes());
        check("matches sees the overflow", false, ItemStack.matches(dirt(BIG), dirt(BIG + 1)));
        ItemStack original = dirt(BIG);
        check("a copy matches its origin", true, ItemStack.matches(original, original.copy()));

        SimpleContainer box = new SimpleContainer(2);
        box.setItem(0, dirt(BIG));
        ItemStack copy = box.getItem(0).copy();
        copy.shrink(10);
        box.setItem(0, copy);
        check("copy, change, put back", BIG - 10, sum(box));
        box.setItem(1, box.getItem(0).copy());
        check("copying to another slot does not copy the overflow", BIG - 10 + W, sum(box));
    }

    private static final int CARRIED_SLOTS = 27;

    private void menus(ServerLevel level) {
        FakePlayer player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "selftest"));
        SimpleContainer chest = new SimpleContainer(27);
        ChestMenu menu = ChestMenu.threeRows(1, player.getInventory(), chest);
        player.containerMenu = menu;
        chest.setItem(0, dirt(BIG));

        menu.clicked(0, 1, ClickType.PICKUP, player);
        check("right click takes half", BIG - BIG / 2, total(menu.getCarried()));
        menu.clicked(1, 1, ClickType.PICKUP, player);
        check("right click places one", 1L, total(chest.getItem(1)));
        menu.clicked(0, 0, ClickType.PICKUP, player);
        check("left click merges", BIG - 1, total(chest.getItem(0)));
        check("cursor empty", true, menu.getCarried().isEmpty());
        menu.clicked(0, 0, ClickType.PICKUP, player);
        check("left click takes all", BIG - 1, total(menu.getCarried()));

        menu.clicked(-999, AbstractContainerMenu.getQuickcraftMask(0, 0), ClickType.QUICK_CRAFT, player);
        for (int slot : new int[]{2, 3, 4}) {
            menu.clicked(slot, AbstractContainerMenu.getQuickcraftMask(1, 0), ClickType.QUICK_CRAFT, player);
        }
        menu.clicked(-999, AbstractContainerMenu.getQuickcraftMask(2, 0), ClickType.QUICK_CRAFT, player);
        check("drag shares evenly", (BIG - 1) / 3, total(chest.getItem(3)));
        check("drag keeps the total", BIG, sum(chest) + total(menu.getCarried()));

        if (menu.getCarried().isEmpty()) {
            menu.setCarried(chest.removeItem(1, 1));
        }
        menu.clicked(10, 0, ClickType.PICKUP_ALL, player);
        check("double click gathers all", BIG, total(menu.getCarried()));
        menu.clicked(5, 0, ClickType.PICKUP, player);
        check("placed whole", BIG, total(chest.getItem(5)));

        menu.clicked(5, 0, ClickType.QUICK_MOVE, player);
        check("shift click into the inventory", BIG, sum(player.getInventory()));
        chest.setItem(7, dirt(W - 1));
        int slot = CARRIED_SLOTS;
        while (menu.getSlot(slot).getItem().isEmpty()) {
            slot++;
        }
        menu.clicked(slot, 0, ClickType.QUICK_MOVE, player);
        check("shift click merges past the window", BIG + W - 1, total(chest.getItem(7)));
        menu.clicked(7, 0, ClickType.SWAP, player);
        check("number key takes it whole", BIG + W - 1, total(player.getInventory().getItem(0)));
        menu.clicked(8, 0, ClickType.SWAP, player);
        check("and puts it back", BIG + W - 1, total(chest.getItem(8)));

        // Int code that puts a copy back, after the stack it was made from has changed.
        chest.clearContent();
        chest.setItem(0, dirt(BIG));
        ItemStack backup = chest.getItem(0).copy();
        chest.getItem(0).shrink(5);
        chest.setItem(0, backup);
        check("undoing with a copy", BIG, total(chest.getItem(0)));
        ItemStack changed = chest.getItem(0).copy();
        ItemStack part = chest.getItem(0).split(5);
        changed.shrink(part.getCount());
        chest.setItem(0, changed);
        check("a changed copy takes the place", BIG - 5, total(chest.getItem(0)));

        // What a broken or hostile client may send.
        for (int[] click : new int[][]{{0, 99}, {0, -7}, {0, 41}}) {
            menu.clicked(click[0], click[1], ClickType.SWAP, player);
        }
        check("number keys that do not exist do nothing", BIG - 5, total(chest.getItem(0)));

        // Creative players.
        chest.clearContent();
        chest.setItem(0, dirt(3));
        player.getAbilities().instabuild = true;
        menu.setCarried(ItemStack.EMPTY);
        menu.clicked(0, 2, ClickType.CLONE, player);
        check("middle click makes a full stack", MAX, total(menu.getCarried()));
        menu.setCarried(ItemStack.EMPTY);
        player.getAbilities().instabuild = false;

        // Limits below Long.MAX_VALUE.
        chest.clearContent();
        chest.setItem(0, of(new ItemStack(Items.IRON_INGOT), 4_000_000_000L));
        menu.setCarried(of(new ItemStack(Items.IRON_INGOT), 3_000_000_000L));
        menu.clicked(0, 0, ClickType.PICKUP, player);
        check("fills up to the item's limit", 5_000_000_000L, total(chest.getItem(0)));
        check("rest stays on the cursor", 2_000_000_000L, total(menu.getCarried()));
        chest.clearContent();
        chest.setItem(0, dirt(MAX - 5));
        menu.setCarried(dirt(10));
        menu.clicked(0, 0, ClickType.PICKUP, player);
        check("fills up to Long.MAX_VALUE", MAX, total(chest.getItem(0)));
        check("rest of that", 5L, total(menu.getCarried()));

        // Slots that cannot hold more than the window.
        SimpleContainer other = new SimpleContainer(27) { };
        ChestMenu plain = ChestMenu.threeRows(2, player.getInventory(), other);
        player.containerMenu = plain;
        plain.setCarried(dirt(BIG));
        plain.clicked(0, 0, ClickType.PICKUP, player);
        check("unknown container takes a window", W, total(other.getItem(0)));
        check("the rest stays", BIG - W, total(plain.getCarried()));
        player.getInventory().setItem(3, plain.getCarried());
        plain.setCarried(ItemStack.EMPTY);
        plain.clicked(1, 3, ClickType.SWAP, player);
        check("number key splits for it", BIG, sum(other, player.getInventory()));
        check("no slot of it past the window", W, total(other.getItem(1)));

        // What the client is told.
        SimpleContainer shown = new SimpleContainer(27);
        ChestMenu synced = ChestMenu.threeRows(3, player.getInventory(), shown);
        long[] sent = new long[1];
        synced.setSynchronizer(new net.minecraft.world.inventory.ContainerSynchronizer() {
            @Override
            public void sendInitialData(AbstractContainerMenu m, net.minecraft.core.NonNullList<ItemStack> items, ItemStack carried, int[] data) {
            }

            @Override
            public void sendSlotChange(AbstractContainerMenu m, int index, ItemStack stack) {
                sent[0] = total(new net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket(3, 0, index, stack).getItem());
            }

            @Override
            public void sendCarriedChange(AbstractContainerMenu m, ItemStack stack) {
            }

            @Override
            public void sendDataChange(AbstractContainerMenu m, int index, int value) {
            }
        });
        shown.setItem(0, dirt(BIG));
        synced.broadcastChanges();
        check("slot change sends the full amount", BIG, sent[0]);
        shown.getItem(0).shrink(1);
        synced.broadcastChanges();
        check("a change of the overflow alone is sent", BIG - 1, sent[0]);
        sent[0] = 0;
        synced.broadcastChanges();
        check("no change, nothing sent", 0L, sent[0]);

        // A mod that empties the cursor after storing what getCount() said.
        player.containerMenu = menu;
        MinecraftForge.EVENT_BUS.post(new TickEvent.PlayerTickEvent(TickEvent.Phase.END, player));
        player.getInventory().clearContent();
        menu.setCarried(dirt(BIG));
        menu.setCarried(ItemStack.EMPTY);
        MinecraftForge.EVENT_BUS.post(new TickEvent.PlayerTickEvent(TickEvent.Phase.END, player));
        check("overflow of an emptied cursor comes back", BIG - W, sum(player.getInventory()));
        player.getInventory().clearContent();

        menu.setCarried(dirt(W));
        LongStacks.grow(menu.getCarried(), 50);
        menu.setCarried(ItemStack.EMPTY);
        MinecraftForge.EVENT_BUS.post(new TickEvent.PlayerTickEvent(TickEvent.Phase.END, player));
        check("also of one that grew on the cursor", 50L, sum(player.getInventory()));
        player.getInventory().clearContent();

        ItemStack picked = dirt(BIG);
        player.getInventory().add(picked);
        player.getInventory().add(dirt(BIG));
        check("inventory.add merges", 2 * BIG, total(player.getInventory().getItem(0)));
        check("inventory.add empties the source", true, picked.isEmpty());
        ItemStack gold = new ItemStack(Items.GOLD_INGOT, 1500);
        player.getInventory().add(gold);
        check("ordinary items as before", 1500L, sum(player.getInventory()) - 2 * BIG);
    }

    private void handlers(ServerLevel level) {
        ItemStackHandler handler = new ItemStackHandler(2) {
            @Override
            protected void onContentsChanged(int slot) {
            }
        };
        ItemStack push = new ItemStack(Items.DIRT, 1_000_000_000);
        for (int i = 0; i < 1000; i++) {
            check1(handler.insertItem(0, push.copy(), true));
            ItemStack rest = handler.insertItem(0, push.copy(), false);
            if (!rest.isEmpty()) {
                handler.insertItem(0, rest, false);
            }
        }
        check("ItemStackHandler holds a trillion", 1_000_000_000_000L, total(handler.getStackInSlot(0)));
        ItemStackHandler loaded = new ItemStackHandler(2);
        loaded.deserializeNBT(handler.serializeNBT());
        check("ItemStackHandler saved", 1_000_000_000_000L, total(loaded.getStackInSlot(0)));
        check("extract simulated", 64L, total(handler.extractItem(0, 64, true)));
        check("extract", 64L, total(handler.extractItem(0, 64, false)));
        check("extract everything gives a window", W, total(handler.extractItem(0, Integer.MAX_VALUE, false)));
        check("rest", 1_000_000_000_000L - 64 - W, total(handler.getStackInSlot(0)));

        ItemStackHandler custom = new ItemStackHandler(1) {
            @Override
            public ItemStack extractItem(int slot, int amount, boolean simulate) {
                return super.extractItem(slot, amount, simulate);
            }
        };
        custom.insertItem(0, new ItemStack(Items.DIRT, (int) W), false);
        check("handler with its own storing stays in the window", 5L, total(custom.insertItem(0, new ItemStack(Items.DIRT, 5), false)));
    }

    private static int unsimulated;

    private static void check1(ItemStack rest) {
        unsimulated += rest.getCount();
    }

    private void world(ServerLevel level) throws Exception {
        BlockPos pos = new BlockPos(level.getSharedSpawnPos().getX(), 200, level.getSharedSpawnPos().getZ());
        level.getChunkAt(pos);
        level.setBlockAndUpdate(pos, Blocks.CHEST.defaultBlockState());
        Container chest = (Container) level.getBlockEntity(pos);
        for (int i = 0; i < chest.getContainerSize(); i++) {
            chest.setItem(i, dirt(BIG));
        }
        BlockPos above = pos.above();
        level.setBlockAndUpdate(above, Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING, Direction.DOWN));
        HopperBlockEntity hopper = (HopperBlockEntity) level.getBlockEntity(above);
        hopper.setItem(0, dirt(100));
        for (int i = 0; i < 200; i++) {
            HopperBlockEntity.pushItemsTick(level, above, hopper.getBlockState(), hopper);
        }
        check("hopper pushes past the window", true, sum(hopper) < 100);
        check("hopper keeps the total", 27 * BIG + 100, sum(chest, hopper));

        IItemHandler capability = level.getBlockEntity(pos).getCapability(ForgeCapabilities.ITEM_HANDLER).orElseThrow(IllegalStateException::new);
        check("chest capability takes more", true, capability.insertItem(3, new ItemStack(Items.DIRT, 1_000_000), false).isEmpty());
        check("chest capability gives", 500L, total(capability.extractItem(3, 500, false)));
        check("chest total", 27 * BIG + 100 + 1_000_000 - 500, sum(chest, hopper));
        CompoundTag saved = level.getBlockEntity(pos).saveWithFullMetadata();
        level.getBlockEntity(pos).load(saved);
        check("chest saved", 27 * BIG + 100 + 1_000_000 - 500, sum(chest, hopper));

        hopper.clearContent();
        long before = sum(chest);
        level.destroyBlock(pos, false);
        List<ItemEntity> drops = level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(3));
        check("broken chest drops all", before, drops.stream().mapToLong(e -> total(e.getItem())).sum());
        check("as one entity per slot", 27, drops.size());

        ItemEntity drop = drops.get(0);
        long inDrop = total(drop.getItem());
        HopperBlockEntity.addItem(hopper, drop);
        check("hopper picks up a window of a drop", W, sum(hopper));
        check("the drop keeps the rest", inDrop - W, total(drop.getItem()));
        CompoundTag entity = new CompoundTag();
        drop.saveWithoutId(entity);
        ItemEntity loaded = new ItemEntity(level, 0, 0, 0, ItemStack.EMPTY);
        loaded.load(entity);
        check("drop saved", inDrop - W, total(loaded.getItem()));
        drops.forEach(ItemEntity::discard);
        level.setBlockAndUpdate(above, Blocks.AIR.defaultBlockState());

        ItemEntity first = new ItemEntity(level, pos.getX(), pos.getY(), pos.getZ(), dirt(BIG));
        ItemEntity second = new ItemEntity(level, pos.getX(), pos.getY(), pos.getZ(), dirt(BIG));
        level.addFreshEntity(first);
        level.addFreshEntity(second);
        Method merge = net.minecraftforge.fml.util.ObfuscationReflectionHelper.findMethod(ItemEntity.class, "m_32069_"); // mergeWithNeighbours
        merge.invoke(first);
        check("drops do not merge by default", BIG, total(first.getItem()));
        // Forge may still be reloading the config file it has just created, which undoes a change.
        for (int i = 0; i < 20 && !first.isRemoved() && !second.isRemoved(); i++) {
            ServerConfig.get().mergeLongDrops.set(true);
            merge.invoke(first);
            Thread.sleep(50);
        }
        ServerConfig.get().mergeLongDrops.set(false);
        ItemEntity merged = first.isRemoved() ? second : first;
        check("drops merge if allowed", 2 * BIG, total(merged.getItem()));
        check("one drop is gone", true, first.isRemoved() != second.isRemoved());

        FakePlayer player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "selftest3"));
        merged.setNoPickUpDelay();
        merged.playerTouch(player);
        check("picked up whole", 2 * BIG, sum(player.getInventory()));
        check("picked up drop is gone", true, merged.isRemoved());
        player.getInventory().clearOrCountMatchingItems(stack -> true, -1, new SimpleContainer(1));
        check("/clear removes all", 0L, sum(player.getInventory()));

        BlockPos shulker = pos.east(3);
        level.setBlockAndUpdate(shulker, Blocks.SHULKER_BOX.defaultBlockState());
        IItemHandler sided = level.getBlockEntity(shulker).getCapability(ForgeCapabilities.ITEM_HANDLER).orElseThrow(IllegalStateException::new);
        sided.insertItem(0, new ItemStack(Items.DIRT, (int) W), false);
        sided.insertItem(0, new ItemStack(Items.DIRT, (int) W), false);
        check("shulker box through its sides", 2 * W, sum((Container) level.getBlockEntity(shulker)));
        level.removeBlock(shulker, false);
    }

    private void mods(ServerLevel level) throws Exception {
        FakePlayer player = new FakePlayer(level, new GameProfile(UUID.randomUUID(), "selftest2"));
        if (ModList.get().isLoaded("ae2")) {
            Ae2Test.run(player);
        }
        if (ModList.get().isLoaded("stack64_taker")) {
            SimpleContainer chest = new SimpleContainer(27);
            ChestMenu menu = ChestMenu.threeRows(5, player.getInventory(), chest);
            player.containerMenu = menu;
            chest.setItem(0, dirt(BIG));
            takeSlot(player, 5, 0, 1L << 40);
            check("Stack64 Taker takes 2^40", 1L << 40, total(menu.getCarried()));
            takeSlot(player, 5, 0, 1L);
            check("and adds one more", (1L << 40) + 1, total(menu.getCarried()));
            takeSlot(player, 5, 0, MAX);
            check("and all the rest", BIG, total(menu.getCarried()));
            check("nothing left", true, chest.getItem(0).isEmpty());
            menu.setCarried(ItemStack.EMPTY);
            chest.setItem(1, new ItemStack(Items.GOLD_INGOT, 900));
            takeSlot(player, 5, 1, 64L);
            check("ordinary take", 64L, total(menu.getCarried()));
            check("ordinary rest", 836L, sum(chest));
            outputs(level, player);
        }
    }

    /** Taking from an output slot has to cost what a click on it costs. */
    private void outputs(ServerLevel level, FakePlayer player) throws Exception {
        ContainerLevelAccess access = ContainerLevelAccess.create(level, BlockPos.ZERO);
        CraftingMenu table = new CraftingMenu(6, player.getInventory(), access);
        player.containerMenu = table;
        table.getSlot(1).set(new ItemStack(Items.OAK_LOG, 3));
        for (int i = 1; i <= 3; i++) {
            CraftingTest.settle();
            takeSlot(player, 6, 0, 64L);
            check("planks after craft " + i, 4L * i, total(table.getCarried()));
            check("logs after craft " + i, 3L - i, total(table.getSlot(1).getItem()));
        }
        takeSlot(player, 6, 0, 64L);
        check("no logs, no planks", 12L, total(table.getCarried()));
        table.setCarried(new ItemStack(Items.STICK));
        table.getSlot(1).set(new ItemStack(Items.OAK_LOG));
        takeSlot(player, 6, 0, 64L);
        check("another item on the cursor: nothing taken", 1L, total(table.getSlot(1).getItem()));
        check("and the result stays", 4L, total(table.getSlot(0).getItem()));
        table.setCarried(ItemStack.EMPTY);

        SimpleContainer furnace = new SimpleContainer(3);
        FurnaceMenu smelting = new FurnaceMenu(7, player.getInventory(), furnace, new SimpleContainerData(4));
        player.containerMenu = smelting;
        furnace.setItem(2, new ItemStack(Items.IRON_INGOT, 1000));
        takeSlot(player, 7, 2, 64L);
        check("part of a furnace output", 64L, total(smelting.getCarried()));
        check("rest of a furnace output", 936L, total(furnace.getItem(2)));

        AnvilMenu anvil = new AnvilMenu(8, player.getInventory(), access);
        player.containerMenu = anvil;
        ItemStack worn = new ItemStack(Items.IRON_PICKAXE);
        worn.setDamageValue(200);
        anvil.getSlot(0).set(worn);
        anvil.getSlot(1).set(new ItemStack(Items.IRON_INGOT));
        takeSlot(player, 8, 2, 1L);
        check("anvil without levels gives nothing", true, anvil.getCarried().isEmpty());
        player.giveExperienceLevels(30);
        takeSlot(player, 8, 2, 1L);
        check("anvil with levels", 1L, total(anvil.getCarried()));
        check("anvil takes levels", true, player.experienceLevel < 30);
        check("anvil uses its inputs", true, anvil.getSlot(0).getItem().isEmpty() && anvil.getSlot(1).getItem().isEmpty());

        MerchantOffers offers = new MerchantOffers();
        offers.add(new MerchantOffer(new ItemStack(Items.EMERALD, 2), new ItemStack(Items.BREAD, 6), 10, 0, 0));
        ClientSideMerchant trader = new ClientSideMerchant(player);
        trader.overrideOffers(offers);
        MerchantMenu trade = new MerchantMenu(9, player.getInventory(), trader);
        player.containerMenu = trade;
        trade.getSlot(0).set(new ItemStack(Items.EMERALD, 5));
        takeSlot(player, 9, 2, 64L);
        check("trade gives", 6L, total(trade.getCarried()));
        check("trade costs", 3L, total(trade.getSlot(0).getItem()));
    }

    static void takeSlot(FakePlayer player, int containerId, int slot, long amount) throws Exception {
        invoke("TakeAmountSlotPacket", "takeAmountFromNormalSlot", player, containerId, slot, amount);
    }

    static void invoke(String packet, String name, Object... arguments) throws Exception {
        for (Method method : Class.forName("dev.stack64taker.Stack64Taker$" + packet).getDeclaredMethods()) {
            if (method.getName().equals(name)) {
                method.setAccessible(true);
                method.invoke(null, arguments);
                return;
            }
        }
        throw new NoSuchMethodException(name);
    }
}
