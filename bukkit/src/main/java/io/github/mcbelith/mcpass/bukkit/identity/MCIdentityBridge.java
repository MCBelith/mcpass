package io.github.mcbelith.mcpass.bukkit.identity;

import io.github.mcbelith.mcpass.common.account.IdentitySource;
import org.bukkit.event.Event;
import org.bukkit.event.EventException;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.plugin.Plugin;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * The only point of contact between MCPass and MCIdentity.
 *
 * <p>MCPass does not compile against MCIdentity. Every call crosses the boundary
 * through {@link MethodHandle}s bound once at enable time against the classes
 * loaded from the running MCIdentity plugin, so no {@code compileOnly} MCIdentity
 * artifact — and no authenticated GitHub Packages repository — is needed to build
 * this project. {@link MethodHandle} is used rather than
 * {@link java.lang.reflect.Method} because these handles sit on hot paths (a pass
 * head right-click, every pass menu open) and a bound handle invokes at close to
 * direct-call speed after JIT compilation, while reflective invocation does not.</p>
 *
 * <p>Identity lookups read MCIdentity's RAM session cache
 * ({@code MCIdentityManager.getSession}), which is synchronous and allocation
 * free, so callers no longer pay a database round trip to resolve the active
 * identity. A player with no equipped identity simply has no session, which is
 * reported as an empty {@link Optional} exactly as the previous asynchronous
 * lookup reported an empty result.</p>
 *
 * <p>MCIdentity is optional. {@link AccountBinding} binds this bridge only when
 * MCIdentity is installed; passes then belong to identities. The bridge binds
 * against MCIdentity 4.0.1 or later. If the installed MCIdentity exposes a
 * different shape, {@link #resolve(Plugin)} logs why and returns an empty
 * {@link Optional} rather than leaving MCPass half-wired.</p>
 */
public final class MCIdentityBridge implements IdentitySource {

    /**
     * The name MCIdentity registers under, as declared in its {@code plugin.yml}
     * and named in the MCPass {@code softdepend} list.
     */
    public static final String PLUGIN_NAME = "MCIdentity";

    /**
     * The MCIdentity provider facade, which reports whether its storage is up.
     */
    private static final String PROVIDER_CLASS = "io.github.mcoriax.mcidentity.common.MCIdentityProvider";

    /**
     * The MCIdentity static manager holding the RAM session cache.
     */
    private static final String MANAGER_CLASS = "io.github.mcoriax.mcidentity.common.MCIdentityManager";

    /**
     * The cached session record describing a player's equipped identity.
     */
    private static final String SESSION_CLASS = "io.github.mcoriax.mcidentity.api.model.ActiveIdentitySession";

    /**
     * The identity key carrying the profession system code.
     */
    private static final String KEY_CLASS = "io.github.mcoriax.mcidentity.api.model.IdentityKey";

    /**
     * The event MCIdentity fires once a player has equipped an identity.
     */
    private static final String EQUIP_EVENT_CLASS = "io.github.mcoriax.mcidentity.bukkit.event.MCIdentityEquipEvent";

    /**
     * The event MCIdentity fires once a player has unequipped an identity.
     */
    private static final String UNEQUIP_EVENT_CLASS = "io.github.mcoriax.mcidentity.bukkit.event.MCIdentityUnequipEvent";

    /**
     * The accessor both identity events expose for the identity they concern.
     */
    private static final String EVENT_IDENTITY_ACCESSOR = "getIdentityUuid";

    /**
     * The MCPass logger, used for the one-shot failure reports.
     */
    private final Logger logger;

    /**
     * The MCIdentity plugin class loader, reused when binding the event classes.
     */
    private final ClassLoader loader;

    /**
     * Handle on {@code MCIdentityProvider.hasDatabase()}.
     */
    private final MethodHandle hasDatabase;

    /**
     * Handle on {@code MCIdentityManager.getSession(UUID)}.
     */
    private final MethodHandle getSession;

    /**
     * Handle on {@code ActiveIdentitySession.identityUuid()}.
     */
    private final MethodHandle sessionIdentityUuid;

    /**
     * Handle on {@code ActiveIdentitySession.identityKey()}.
     */
    private final MethodHandle sessionIdentityKey;

    /**
     * Handle on {@code IdentityKey.getProfessionCode()}.
     */
    private final MethodHandle keyProfessionCode;

    /**
     * Whether a lookup failure has already been reported, so a broken binding
     * cannot flood the console from a hot path.
     */
    private volatile boolean lookupFailureLogged;

    /**
     * Creates the bridge around handles already bound by {@link #resolve(Plugin)}.
     * @param logger The MCPass logger.
     * @param loader The MCIdentity plugin class loader.
     * @param hasDatabase Handle on the provider's storage readiness check.
     * @param getSession Handle on the RAM session cache lookup.
     * @param sessionIdentityUuid Handle on the session's identity UUID accessor.
     * @param sessionIdentityKey Handle on the session's identity key accessor.
     * @param keyProfessionCode Handle on the key's profession code accessor.
     */
    private MCIdentityBridge(Logger logger, ClassLoader loader, MethodHandle hasDatabase, MethodHandle getSession,
                             MethodHandle sessionIdentityUuid, MethodHandle sessionIdentityKey,
                             MethodHandle keyProfessionCode) {
        this.logger = logger;
        this.loader = loader;
        this.hasDatabase = hasDatabase;
        this.getSession = getSession;
        this.sessionIdentityUuid = sessionIdentityUuid;
        this.sessionIdentityKey = sessionIdentityKey;
        this.keyProfessionCode = keyProfessionCode;
    }

    /**
     * Binds every handle against the running MCIdentity plugin.
     *
     * <p>MCPass declares MCIdentity in its {@code plugin.yml} {@code softdepend}
     * list, so an installed MCIdentity is enabled first and its classes are
     * resolvable here.
     * Binding happens once at enable time; the resulting handles are reused for
     * the lifetime of the plugin.</p>
     * @param plugin The MCPass plugin doing the binding.
     * @return The bridge, or empty when MCIdentity is absent or incompatible.
     */
    public static Optional<MCIdentityBridge> resolve(Plugin plugin) {
        Logger logger = plugin.getLogger();
        Plugin corePlugin = plugin.getServer().getPluginManager().getPlugin(PLUGIN_NAME);
        if (corePlugin == null) {
            return Optional.empty();
        }
        try {
            ClassLoader loader = corePlugin.getClass().getClassLoader();
            MethodHandles.Lookup lookup = MethodHandles.publicLookup();

            Class<?> providerClass = Class.forName(PROVIDER_CLASS, false, loader);
            MethodHandle hasDatabaseMH = lookup.findStatic(providerClass, "hasDatabase",
                MethodType.methodType(boolean.class));

            Class<?> managerClass = Class.forName(MANAGER_CLASS, false, loader);
            MethodHandle getSessionMH = lookup.findStatic(managerClass, "getSession",
                MethodType.methodType(Optional.class, UUID.class));

            Class<?> sessionClass = Class.forName(SESSION_CLASS, false, loader);
            MethodHandle identityUuidMH = lookup.findVirtual(sessionClass, "identityUuid",
                MethodType.methodType(UUID.class));

            Class<?> keyClass = Class.forName(KEY_CLASS, false, loader);
            MethodHandle identityKeyMH = lookup.findVirtual(sessionClass, "identityKey",
                MethodType.methodType(keyClass));
            MethodHandle professionCodeMH = lookup.findVirtual(keyClass, "getProfessionCode",
                MethodType.methodType(String.class));

            return Optional.of(new MCIdentityBridge(logger, loader, hasDatabaseMH, getSessionMH,
                identityUuidMH, identityKeyMH, professionCodeMH));
        } catch (ReflectiveOperationException | RuntimeException e) {
            logger.severe("Could not bind to the MCIdentity session cache ("
                + e.getClass().getSimpleName() + ": " + e.getMessage()
                + "). The installed MCIdentity version may be incompatible.");
            return Optional.empty();
        }
    }

    /**
     * Whether MCIdentity's storage is initialized and identities can be resolved.
     * @return True when MCIdentity is ready to answer identity lookups.
     */
    @Override
    public boolean isReady() {
        try {
            return (boolean) hasDatabase.invoke();
        } catch (Throwable e) {
            logLookupFailureOnce(e);
            return false;
        }
    }

    /**
     * Reads the identity a player currently has equipped from MCIdentity's RAM
     * session cache. Synchronous and safe to call on the server thread.
     * @param playerUuid The player's base UUID.
     * @return The active identity, or empty when the player has none equipped.
     */
    public Optional<ActiveIdentity> activeIdentity(UUID playerUuid) {
        if (playerUuid == null) {
            return Optional.empty();
        }
        try {
            Optional<?> optional = (Optional<?>) getSession.invoke(playerUuid);
            if (optional.isEmpty()) {
                return Optional.empty();
            }

            Object session = optional.get();
            UUID identityUuid = (UUID) sessionIdentityUuid.invoke(session);
            if (identityUuid == null) {
                return Optional.empty();
            }
            Object key = sessionIdentityKey.invoke(session);
            String profession = key == null ? null : (String) keyProfessionCode.invoke(key);

            return Optional.of(new ActiveIdentity(identityUuid, profession));
        } catch (Throwable e) {
            logLookupFailureOnce(e);
            return Optional.empty();
        }
    }

    /** {@inheritDoc} */
    @Override
    public Optional<UUID> activeIdentityUuid(UUID playerUuid) {
        return activeIdentity(playerUuid).map(ActiveIdentity::identityUuid);
    }

    /**
     * Subscribes to MCIdentity's equip and unequip events without naming their
     * types at compile time.
     *
     * <p>An {@code @EventHandler} method would need the event class on the
     * compile classpath, so the events are registered through
     * {@code PluginManager.registerEvent} with a class resolved by name and an
     * executor that reads the identity UUID through a bound handle. Both are
     * registered at {@link EventPriority#MONITOR} ignoring cancelled events, so
     * MCPass observes only swaps that actually took effect and never alters
     * them.</p>
     * @param plugin The MCPass plugin the handlers are registered under.
     * @param onEquip Called with the identity UUID once it has been equipped.
     * @param onUnequip Called with the identity UUID once it has been unequipped.
     * @return True when both events were registered.
     */
    public boolean subscribeIdentitySwaps(Plugin plugin, Consumer<UUID> onEquip, Consumer<UUID> onUnequip) {
        boolean equip = registerIdentityEvent(plugin, EQUIP_EVENT_CLASS, onEquip);
        boolean unequip = registerIdentityEvent(plugin, UNEQUIP_EVENT_CLASS, onUnequip);
        return equip && unequip;
    }

    /**
     * Registers one identity event by class name.
     * @param plugin The MCPass plugin the handler is registered under.
     * @param className The fully qualified MCIdentity event class name.
     * @param action Called with the identity UUID carried by the event.
     * @return True when the event was registered.
     */
    private boolean registerIdentityEvent(Plugin plugin, String className, Consumer<UUID> action) {
        try {
            Class<? extends Event> eventClass = Class.forName(className, false, loader).asSubclass(Event.class);
            MethodHandle identityUuid = MethodHandles.publicLookup()
                .findVirtual(eventClass, EVENT_IDENTITY_ACCESSOR, MethodType.methodType(UUID.class));

            // A bare marker: the executor below carries the behaviour, so this
            // listener exists only to give Bukkit a registration owner.
            Listener listener = new Listener() {
            };

            plugin.getServer().getPluginManager().registerEvent(eventClass, listener, EventPriority.MONITOR,
                (ignoredListener, event) -> {
                    if (!eventClass.isInstance(event)) {
                        return;
                    }
                    try {
                        UUID identity = (UUID) identityUuid.invoke(event);
                        if (identity != null) {
                            action.accept(identity);
                        }
                    } catch (Throwable e) {
                        throw new EventException(e);
                    }
                }, plugin, true);
            return true;
        } catch (ReflectiveOperationException | RuntimeException e) {
            logger.severe("Could not subscribe to the MCIdentity event " + className + " ("
                + e.getClass().getSimpleName() + ": " + e.getMessage()
                + "). Cached pass data will not follow identity swaps.");
            return false;
        }
    }

    /**
     * Reports the first lookup failure and stays quiet afterwards, so a broken
     * binding cannot flood the console from a hot path.
     * @param error The failure to report.
     */
    private void logLookupFailureOnce(Throwable error) {
        if (lookupFailureLogged) {
            return;
        }
        lookupFailureLogged = true;
        logger.log(Level.WARNING, "Failed to read the active identity from MCIdentity. "
            + "Integration features will stay inactive until this is resolved. "
            + "This message is logged once.", error);
    }
}
