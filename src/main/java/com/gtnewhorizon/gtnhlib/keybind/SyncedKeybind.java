package com.gtnewhorizon.gtnhlib.keybind;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.Supplier;

import net.minecraft.client.settings.KeyBinding;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;

import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

import com.gtnewhorizon.gtnhlib.eventbus.EventBusSubscriber;
import com.gtnewhorizon.gtnhlib.network.NetworkHandler;

import cpw.mods.fml.client.registry.ClientRegistry;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import it.unimi.dsi.fastutil.ints.Int2BooleanMap;
import it.unimi.dsi.fastutil.ints.Int2BooleanOpenHashMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectMap;
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;

/**
 * Server-backed keybindings, allowing you to read the state of a key press on the server per-player. <br>
 * <br>
 * Supports both:
 * <ul>
 * <li>"Key held" - Is this key currently held down by the player
 * <li>"Key pressed" - Listener event fired when the player clicks a key
 * </ul>
 *
 * @author serenibyss
 * @since 0.6.5
 */
@SuppressWarnings("unused")
@EventBusSubscriber(side = Side.CLIENT)
public final class SyncedKeybind {

    private static final Int2ObjectMap<SyncedKeybind> KEYBINDS = new Int2ObjectOpenHashMap<>();
    private static final Map<String, List<SyncedKeybind>> NAMED_KEYBINDS = new HashMap<>();
    private static int syncIndex = 0;

    private final int syncId;
    private final String registrationId;

    @SideOnly(Side.CLIENT)
    private KeyBinding keybinding;
    @SideOnly(Side.CLIENT)
    private int keyCode;
    @SideOnly(Side.CLIENT)
    private boolean isKeyDown;

    private static final Int2BooleanMap updatingKeyDown = new Int2BooleanOpenHashMap();

    private final WeakHashMap<EntityPlayerMP, Boolean> serverMapping = new WeakHashMap<>();
    private final WeakHashMap<EntityPlayerMP, Set<IKeyPressedListener>> playerListeners = new WeakHashMap<>();
    private final Set<IKeyPressedListener> globalListeners = Collections.newSetFromMap(new WeakHashMap<>());

    // Doubly-wrapped supplier for client-side only type
    private SyncedKeybind(Supplier<Supplier<KeyBinding>> keybindingGetter) {
        this(minecraftRegistrationId(registrationSource()));
        if (FMLCommonHandler.instance().getSide().isClient()) {
            this.keybinding = keybindingGetter.get().get();
        }
    }

    private SyncedKeybind(int keyCode) {
        this(rawRegistrationId(keyCode));
        if (FMLCommonHandler.instance().getSide().isClient()) {
            this.keyCode = keyCode;
        }
    }

    private SyncedKeybind(String nameKey, String categoryKey, int keyCode) {
        this(configurableRegistrationId(nameKey, categoryKey));
        if (FMLCommonHandler.instance().getSide().isClient()) {
            this.keybinding = (KeyBinding) createKeyBinding(nameKey, categoryKey, keyCode);
        }
    }

    SyncedKeybind(String registrationId) {
        this.registrationId = registrationId;
        this.syncId = syncIndex++;
        KEYBINDS.put(syncId, this);
        NAMED_KEYBINDS.computeIfAbsent(registrationId, ignored -> new ArrayList<>()).add(this);
    }

    /**
     * Create a Keybind wrapper around a Minecraft {@link KeyBinding}.
     *
     * @param mcKeybinding Doubly-wrapped supplier around a keybinding from
     *                     {@link net.minecraft.client.settings.GameSettings Minecraft.getMinecraft().gameSettings}.
     */
    public static SyncedKeybind createFromMC(Supplier<Supplier<KeyBinding>> mcKeybinding) {
        return new SyncedKeybind(mcKeybinding);
    }

    /**
     * Create a new Keybind for a specified key code.
     *
     * @param keyCode The key code.
     */
    public static SyncedKeybind create(int keyCode) {
        return new SyncedKeybind(keyCode);
    }

    /**
     * Create a new Keybind with server held and pressed syncing to server.<br>
     * Will automatically create a keybinding entry in the MC settings page.
     *
     * @param nameKey     Translation key for the keybinding name.
     * @param categoryKey Translation key for the keybinding options category.
     * @param keyCode     The key code, from {@link Keyboard}.
     */
    public static SyncedKeybind createConfigurable(String nameKey, String categoryKey, int keyCode) {
        return new SyncedKeybind(nameKey, categoryKey, keyCode);
    }

    /**
     * Check if a player is currently holding down this key.
     *
     * @param player The player to check.
     *
     * @return If the key is held.
     */
    public boolean isKeyDown(EntityPlayer player) {
        if (player.worldObj.isRemote) {
            if (keybinding != null) {
                // fallback on the client when in a gui
                return keybinding.getIsKeyPressed()
                        || (keybinding.getKeyCode() < 0 ? Mouse.isButtonDown(keybinding.getKeyCode() + 100)
                                : Keyboard.isKeyDown(keybinding.getKeyCode()));
            }
            return Keyboard.isKeyDown(keyCode);
        }
        Boolean isKeyDown = serverMapping.get((EntityPlayerMP) player);
        return isKeyDown != null ? isKeyDown : false;
    }

    /**
     * Registers an {@link IKeyPressedListener} to this key, which will have its {@link IKeyPressedListener#onKeyPressed
     * onKeyPressed} method called when the provided player presses this key.
     *
     * @param player   The player who owns this listener.
     * @param listener The handler for the key clicked event.
     */
    public SyncedKeybind registerPlayerListener(EntityPlayerMP player, IKeyPressedListener listener) {
        Set<IKeyPressedListener> listenerSet = playerListeners
                .computeIfAbsent(player, k -> Collections.newSetFromMap(new WeakHashMap<>()));
        listenerSet.add(listener);
        return this;
    }

    /**
     * Remove a player's listener on this keybinding for a provided player.
     *
     * @param player   The player who owns this listener.
     * @param listener The handler for the key clicked event.
     */
    public void removePlayerListener(EntityPlayerMP player, IKeyPressedListener listener) {
        Set<IKeyPressedListener> listenerSet = playerListeners.get(player);
        if (listenerSet != null) {
            listenerSet.remove(listener);
        }
    }

    /**
     * Registers an {@link IKeyPressedListener} to this key, which will have its {@link IKeyPressedListener#onKeyPressed
     * onKeyPressed} method called when any player presses this key.
     *
     * @param listener The handler for the key clicked event.
     */
    public SyncedKeybind registerGlobalListener(IKeyPressedListener listener) {
        globalListeners.add(listener);
        return this;
    }

    /**
     * Remove a global listener on this keybinding.
     *
     * @param listener The handler for the key clicked event.
     */
    public void removeGlobalListener(IKeyPressedListener listener) {
        globalListeners.remove(listener);
    }

    static SyncedKeybind getFromSyncId(int id) {
        return KEYBINDS.get(id);
    }

    static List<SyncedKeybind> getFromRegistrationId(String id) {
        List<SyncedKeybind> keybinds = NAMED_KEYBINDS.get(id);
        return keybinds == null ? Collections.emptyList() : keybinds;
    }

    static String getRegistrationId(int id) {
        SyncedKeybind keybind = KEYBINDS.get(id);
        return keybind == null ? null : keybind.registrationId;
    }

    int getSyncId() {
        return syncId;
    }

    private static StackTraceElement registrationSource() {
        // The vanilla API supplies no name and its supplier must not be evaluated on a dedicated server.
        for (StackTraceElement frame : new Throwable().getStackTrace()) {
            if (!frame.getClassName().equals(SyncedKeybind.class.getName())) return frame;
        }
        return null;
    }

    static String configurableRegistrationId(String nameKey, String categoryKey) {
        String name = nameKey == null ? "" : nameKey;
        String category = categoryKey == null ? "" : categoryKey;
        return "configurable:" + category.length() + ":" + category + name.length() + ":" + name;
    }

    static String rawRegistrationId(int keyCode) {
        return "raw:" + keyCode;
    }

    static String minecraftRegistrationId(StackTraceElement source) {
        if (source == null) return "minecraft:unknown";
        return "minecraft:" + source.getClassName() + "#" + source.getMethodName() + ":" + source.getLineNumber();
    }

    // Server-side indirection
    @SideOnly(Side.CLIENT)
    private Object createKeyBinding(String nameLangKey, String category, int button) {
        KeyBinding keybinding = new KeyBinding(nameLangKey, button, category);
        ClientRegistry.registerKeyBinding(keybinding);
        return keybinding;
    }

    @SubscribeEvent
    @SideOnly(Side.CLIENT)
    public static void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase == TickEvent.Phase.START) {
            updatingKeyDown.clear();
            for (var entry : KEYBINDS.int2ObjectEntrySet()) {
                SyncedKeybind keybind = entry.getValue();
                boolean previousKeyDown = keybind.isKeyDown;

                if (keybind.keybinding != null) {
                    keybind.isKeyDown = keybind.keybinding.getIsKeyPressed();
                } else {
                    keybind.isKeyDown = Keyboard.isKeyDown(keybind.keyCode);
                }

                if (previousKeyDown != keybind.isKeyDown) {
                    updatingKeyDown.put(entry.getIntKey(), keybind.isKeyDown);
                }
            }
            if (!updatingKeyDown.isEmpty()) {
                NetworkHandler.instance.sendToServer(new PacketKeyDown(updatingKeyDown));
            }
        }
    }

    // Updated by the packet handler
    void serverActivate(boolean keyDown, EntityPlayerMP player) {
        this.serverMapping.put(player, keyDown);

        // Iterate over snapshots: listeners may register or unregister themselves (or others) from inside
        // onKeyPressed, and live WeakHashMap-backed sets would fail fast with ConcurrentModificationException.
        // Player listeners
        Set<IKeyPressedListener> listenerSet = playerListeners.get(player);
        if (listenerSet != null && !listenerSet.isEmpty()) {
            for (IKeyPressedListener listener : new ArrayList<>(listenerSet)) {
                listener.onKeyPressed(player, this, keyDown);
            }
        }
        // Global listeners
        for (IKeyPressedListener listener : new ArrayList<>(globalListeners)) {
            listener.onKeyPressed(player, this, keyDown);
        }
    }

    @SideOnly(Side.CLIENT)
    public int getKeyCode() {
        return keybinding != null ? keybinding.getKeyCode() : keyCode;
    }

    @SideOnly(Side.CLIENT)
    public KeyBinding getKeybinding() {
        return keybinding;
    }
}
