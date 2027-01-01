/***************************************************************************
 *                    (C) Copyright 2003-2025 - Marauroa                   *
 ***************************************************************************
 ***************************************************************************
 *                                                                         *
 *   This program is free software; you can redistribute it and/or modify  *
 *   it under the terms of the GNU General Public License as published by  *
 *   the Free Software Foundation; either version 2 of the License, or     *
 *   (at your option) any later version.                                   *
 *                                                                         *
 ***************************************************************************/
package games.stendhal.server.core.engine;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.apache.log4j.Level;
import org.apache.log4j.Logger;

import games.stendhal.common.Debug;
import games.stendhal.common.constants.Events;
import games.stendhal.common.NotificationType;
import games.stendhal.common.filter.FilterCriteria;
import games.stendhal.server.actions.CommandCenter;
import games.stendhal.server.actions.admin.AdministrationAction;
import games.stendhal.server.core.account.AccountCreator;
import games.stendhal.server.core.account.CharacterCreator;
import games.stendhal.server.core.engine.db.StendhalWebsiteDAO;
import games.stendhal.server.core.engine.dbcommand.SetOnlineStatusCommand;
import games.stendhal.server.core.engine.transformer.PlayerTransformer;
import games.stendhal.server.core.events.TurnListener;
import games.stendhal.server.core.events.TurnNotifier;
import games.stendhal.server.core.events.TutorialNotifier;
import games.stendhal.server.core.rp.StendhalQuestSystem;
import games.stendhal.server.core.rp.StendhalRPAction;
import games.stendhal.server.core.scripting.ScriptRunner;
import games.stendhal.server.entity.Entity;
import games.stendhal.server.entity.RPEntity;
import games.stendhal.server.entity.npc.NPCList;
import games.stendhal.server.entity.npc.behaviour.impl.OutfitChangerBehaviour.ExpireOutfit;
import games.stendhal.server.entity.player.AfkTimeouter;
import games.stendhal.server.entity.player.Player;
import games.stendhal.server.events.PlayerLoggedOnEvent;
import games.stendhal.server.events.PlayerLoggedOutEvent;
import games.stendhal.server.extension.StendhalServerExtension;
import marauroa.common.Configuration;
import marauroa.common.Pair;
import marauroa.common.game.AccountResult;
import marauroa.common.game.CharacterResult;
import marauroa.common.game.IRPZone;
import marauroa.common.game.RPAction;
import marauroa.common.game.RPObject;
import marauroa.common.io.UnicodeSupportingInputStreamReader;
import marauroa.server.db.command.DBCommand;
import marauroa.server.db.command.DBCommandPriority;
import marauroa.server.db.command.DBCommandQueue;
import marauroa.server.game.Statistics;
import marauroa.server.game.db.DAORegister;
import marauroa.server.game.dbcommand.LogGameEventCommand;
import marauroa.server.game.rp.IRPRuleProcessor;
import marauroa.server.game.rp.RPServerManager;

/**
 * adds game rules for Stendhal to the marauroa environment.
 *
 * @author hendrik
 */
public class StendhalRPRuleProcessor implements IRPRuleProcessor {
	private static final Set<String> PUBLIC_DATA_DIRECTORIES = new HashSet<>(Arrays.asList(
			"font", "gui", "languages", "maps", "music", "sounds", "sprites"));
	/** The logger instance. */
	private static final Logger logger = Logger.getLogger(StendhalRPRuleProcessor.class);
	/** The Singleton instance. */
	protected static StendhalRPRuleProcessor instance;

	/** only log the first exception while reading welcome URL. */
	private static boolean firstWelcomeException = true;
	/** list of super admins read from admins.list. */
	private static Map<String, String> adminNames;
	/** welcome message unless overwritten by an URL */
	private static String welcomeMessage = "Witaj w #'PolanieOnLine'! Odwiedź stronę - #'polanieonline.eu'! \nPamiętaj, aby nikomu ~'nie udostępniać' hasła do swojego konta! Jeżeli znalazłeś jakieś błędy w grze to zgłoś to nam do ~'supportu'.";
	/** welcome text resolved during server startup, never over HTTP in onInit. */
	private static volatile String cachedWelcomeMessage = welcomeMessage;

	private RPServerManager rpman;
	private final EndTurnDiagnostics endTurnDiagnostics = new EndTurnDiagnostics();

	/** a list of online players */
	protected PlayerList onlinePlayers;
	private final List<Player> playersRmText;

	/**
	 * A list of RPEntities that were killed in the current turn, together with the
	 * Entity that killed it.
	 */
	private final List<Pair<RPEntity, Entity>> entityToKill;

	/** a list of zone that should be removed (like vaults) */
	private final List<StendhalRPZone> zonesToRemove = new LinkedList<StendhalRPZone>();

	private LinkedList<marauroa.server.game.rp.GameEvent> gameEvents = new LinkedList<>();

	/**
	 * gets the singleton instance of StendhalRPRuleProcessor
	 *
	 * @return StendhalRPRuleProcessor
	 */
	public static StendhalRPRuleProcessor get() {
		synchronized (StendhalRPRuleProcessor.class) {
			if (instance == null) {
				StendhalRPRuleProcessor instance = new StendhalRPRuleProcessor();
				StendhalRPRuleProcessor.instance = instance;
				new GameEvent("server system", "startup").raise();
				AfkTimeouter.create();
			}
		}

		return instance;
	}

	/**
	 * creates a new StendhalRPRuleProcessor
	 */
	protected StendhalRPRuleProcessor() {
		onlinePlayers = new PlayerList();
		playersRmText = new LinkedList<Player>();
		entityToKill = new LinkedList<Pair<RPEntity, Entity>>();
	}

	/**
	 * gets a list of online players
	 *
	 * @return list of online players
	 */
	public PlayerList getOnlinePlayers() {
		return onlinePlayers;
	}

	@Override
	public void setContext(final RPServerManager rpman) {
		try {
			/*
			 * Print version information.
			 */
			String preRelease = "";
			if (Debug.PRE_RELEASE_VERSION != null) {
				preRelease = " - " + preRelease;
			}
			logger.info("Running PolanieOnLine server VERSION " + Debug.VERSION + preRelease);
			Translate.init();

			this.rpman = rpman;
			StendhalRPAction.initialize(rpman);

			/* Initialize quests */
			final StendhalQuestSystem questSystem = StendhalQuestSystem.get();
			questSystem.init();

			new ScriptRunner().init();

			/* initialize quests stored in cache */
			questSystem.loadCachedQuests();

			/* actions registered to be executed at end of server startup */
			CachedActionManager.get().run();

			final Configuration config = Configuration.getConfiguration();
			loadAdminsFromFile();
			cachedWelcomeMessage = resolveWelcomeMessage(config);
			try {
				final String[] extensionsToLoad = config.get("server_extension").split(",");
				for (final String element : extensionsToLoad) {
					String extension = null;
					try {
						extension = element;
						if (extension.length() > 0) {
							StendhalServerExtension.getInstance(config.get(extension)).init();
						}
					} catch (final RuntimeException ex) {
						logger.error("Error while loading extension: " + extension, ex);
					}
				}
			} catch (final RuntimeException ep) {
				logger.info("No server extensions configured in ini file.");
			}

			// Remove online info from database.
			DAORegister.get().get(StendhalWebsiteDAO.class).clearOnlineStatus();
		} catch (final Exception e) {
			logger.error("cannot set Context. exiting", e);
			System.exit(-1);
		}
	}

	@Override
	public boolean checkGameVersion(final String game, final String version) {
		try {
			if (!game.equals(Configuration.getConfiguration().get("server_typeGame", "polanieonline"))) {
				logger.warn("Client for game " + game + " is trying to login to server for game "
						+ Configuration.getConfiguration().get("server_typeGame", "polanieonline")
						+ ", as defined in server configuration file (usually server.ini) with key server_typeGame (defaults to \"stendhal\" if not present).");
				return false;
			}
			if (Debug.VERSION.compareTo(version) > 0) {
				logger.warn("Client version: " + version);
			}
			return true;
		} catch (IOException e) {
			logger.error(e, e);
			return false;
		}
	}

	/**
	 * Kills an RPEntity.
	 *
	 * @param entity
	 * @param killer
	 */
	public void killRPEntity(final RPEntity entity, final Entity killer) {
		entityToKill.add(new Pair<RPEntity, Entity>(entity, killer));
	}

	/**
	 * Checks whether the given RPEntity has been killed this turn.
	 *
	 * @param entity The entity to check.
	 * @return pair of killed, killer if the specified entity did logout while
	 *         dying, <code>null</code> otherwise.
	 */
	private Pair<RPEntity, Entity> removedKilled(final RPEntity entity) {
		Iterator<Pair<RPEntity, Entity>> itr = entityToKill.iterator();
		while (itr.hasNext()) {
			Pair<RPEntity, Entity> entry = itr.next();
			if (entity.equals(entry.first())) {
				itr.remove();
				return entry;
			}
		}
		return null;
	}

	public void removePlayerText(final Player player) {
		playersRmText.add(player);
	}

	/**
	 * Finds an online player with a specific name.
	 *
	 * @param name The player's name
	 * @return The player, or null if no player with the given name is currently
	 *         online.
	 */
	public Player getPlayer(final String name) {
		return onlinePlayers.getOnlinePlayer(name);
	}

	@Override
	public boolean onActionAdd(final RPObject caster, final RPAction action, final List<RPAction> actionList) {
		return true;
	}

	@Override
	public void execute(final RPObject caster, final RPAction action) {
		if (caster instanceof Player) {
			((Player) caster).setLastClientActionTimestamp(System.currentTimeMillis());
		}
		CommandCenter.execute(caster, action);
	}

	public int getTurn() {
		return rpman.getTurn();
	}

	/** Notify it when a new turn happens. */
	@Override
	public synchronized void beginTurn() {
		final long start = System.nanoTime();

		try {
			destroyObsoleteZones();
		} catch (final Exception e) {
			logger.error("error in beginTurn", e);
		}

		try {
			executeZonePreLogic();
		} catch (final Exception e) {
			logger.error("error in beginTurn", e);
		}

		try {
			logNumberOfPlayersOnline();
		} catch (final Exception e) {
			logger.error("error in beginTurn", e);
		}

		try {
			handleKilledEntities();
		} catch (final Exception e) {
			logger.error("error in beginTurn", e);
		}

		try {
			executePlayerLogic();
		} catch (final Exception e) {
			logger.error("error in beginTurn", e);
		}

		try {
			executeNPCsPreLogic();
		} catch (final Exception e) {
			logger.error("error in beginTurn", e);
		}

		try {
			handlePlayersRmTexts();
		} catch (final Exception e) {
			logger.error("error in beginTurn", e);
		}
		logger.debug("Begin turn: " + (System.nanoTime() - start) / 1000000.0);
	}

	private void destroyObsoleteZones() {
		StendhalRPWorld world = SingletonRepository.getRPWorld();
		for (StendhalRPZone zone : zonesToRemove) {
			zone.onRemoved();
			world.removeZone(zone);
		}
		zonesToRemove.clear();

	}

	protected void logNumberOfPlayersOnline() {
		Statistics.getStatistics().set("Players logged", getOnlinePlayers().size());
	}

	protected void handlePlayersRmTexts() {
		for (final Player player : playersRmText) {
			if (player.has("text")) {
				player.remove("text");
				if (player.has(Events.CHAT_ITEM_ID)) {
					player.remove(Events.CHAT_ITEM_ID);
				}
				player.notifyWorldAboutChanges();
			}
		}
		playersRmText.clear();
	}

	protected void executeNPCsPreLogic() {
		final NPCList npcList = SingletonRepository.getNPCList();
		final Set<String> npcs = npcList.getNPCs();
		for (final String npc : npcs) {
			npcList.get(npc).preLogic();
		}
	}

	protected void executePlayerLogic() {
		getOnlinePlayers().forAllPlayersExecute(new Task<Player>() {
			@Override
			public void execute(final Player player) {
				try {
					player.logic();
				} catch (final Exception e) {
					logger.error("Error in player logic", e);
				}
			}
		});
	}

	protected void executeZonePreLogic() {
		for (final IRPZone zoneI : SingletonRepository.getRPWorld()) {
			((StendhalRPZone) zoneI).preLogic();
		}
	}

	protected void handleKilledEntities() {
		for (final Pair<RPEntity, Entity> entry : entityToKill) {
			try {
				entry.first().onDead(entry.second());
			} catch (final Exception e) {
				logger.error("error while handling killed entities", e);
			}
		}
		entityToKill.clear();
	}

	@Override
	public synchronized void endTurn() {
		final int currentTurn = getTurn();
		final long endTurnStartNanos = System.nanoTime();
		endTurnDiagnostics.reset();
		try {
			final TurnNotifier turnNotifier = SingletonRepository.getTurnNotifier();
			final long notifierStartNanos = System.nanoTime();
			try {
				turnNotifier.logic(currentTurn, endTurnDiagnostics);
			} finally {
				endTurnDiagnostics.recordTurnNotifierDuration(
						System.nanoTime() - notifierStartNanos);
			}

			for (final IRPZone zoneI : SingletonRepository.getRPWorld()) {
				final StendhalRPZone zone = (StendhalRPZone) zoneI;
				final long zoneStartNanos = System.nanoTime();
				try {
					zone.logic();
				} finally {
					endTurnDiagnostics.recordZone(zone.getName(),
							System.nanoTime() - zoneStartNanos);
				}
			}
		} catch (final Exception e) {
			logger.error("error in endTurn", e);
		} finally {
			final long elapsedNanos = System.nanoTime() - endTurnStartNanos;
			endTurnDiagnostics.finish(elapsedNanos);
			if (elapsedNanos >= slowEndTurnThresholdNanos()) {
				logger.warn(endTurnDiagnostics.format(currentTurn));
			}
		}
	}

	private long slowEndTurnThresholdNanos() {
		final long turnDurationMs = rpman == null ? 300L : rpman.getTurnDuration();
		return Math.max(50L, turnDurationMs / 2L) * 1000000L;
	}

	private static void loadAdminsFromFile() {
		synchronized (StendhalRPRuleProcessor.class) {
			if (adminNames != null) {
				return;
			}
			final Map<String, String> tempAdminNames = new HashMap<String, String>();
			final String adminFilename = "data/conf/admins.txt";
			try {
				final InputStream is = StendhalRPRuleProcessor.class.getClassLoader()
						.getResourceAsStream(adminFilename);
				if (is == null) {
					logger.info(adminFilename + " does not exist.");
					adminNames = tempAdminNames;
					return;
				}
				final BufferedReader in = new BufferedReader(new UnicodeSupportingInputStreamReader(is));
				try {
					String line;
					while ((line = in.readLine()) != null) {
						final String[] tokens = line.split("=");
						if (tokens.length >= 2) {
							tempAdminNames.put(tokens[0].trim(), tokens[1].trim());
						} else {
							tempAdminNames.put(tokens[0].trim(),
									Integer.toString(AdministrationAction.REQUIRED_ADMIN_LEVEL_FOR_SUPER));
						}
					}
				} catch (final Exception e) {
					logger.error("Error loading admin names from: " + adminFilename, e);
				} finally {
					in.close();
				}
			} catch (final IOException e) {
				logger.error("Error loading admin names from: " + adminFilename, e);
			}
			adminNames = tempAdminNames;
		}
	}

	private static void applyAdminLevel(final Player player) {
		loadAdminsFromFile();
		final String adminLevel = adminNames.get(player.getName());
		if (adminLevel != null) {
			player.setAdminLevel(Integer.parseInt(adminLevel));
		}
	}

	private static String resolveWelcomeMessage(final Configuration config) {
		String msg = welcomeMessage;
		try {
			if (config.has("server_welcome")) {
				msg = config.get("server_welcome");
				if (msg.startsWith("http://") || msg.startsWith("https://")) {
					final URI uri = new URI(msg);
					final HttpURLConnection connection = (HttpURLConnection) uri.toURL().openConnection();
					connection.setInstanceFollowRedirects(false);
					connection.setConnectTimeout(Math.max(1,
							config.getInt("server_welcome_connect_timeout_ms", 2000)));
					connection.setReadTimeout(Math.max(1,
							config.getInt("server_welcome_read_timeout_ms", 2000)));
					try {
						final BufferedReader br = new BufferedReader(
								new InputStreamReader(connection.getInputStream(), "UTF-8"));
						try {
							final String remoteMessage = br.readLine();
							if (remoteMessage != null) {
								msg = remoteMessage;
							}
						} finally {
							br.close();
						}
					} finally {
						connection.disconnect();
					}
				}
			}
		} catch (final IOException | URISyntaxException e) {
			if (firstWelcomeException) {
				logger.warn("Can't preload server_welcome; using fallback message", e);
				firstWelcomeException = false;
			}
			msg = welcomeMessage;
		}
		return msg;
	}

	@Override
	public synchronized boolean onInit(final RPObject object) {
		try {
			if (object == null) {
				logger.error("onInit: object = null", new Throwable());
				return false;
			}

			if (object instanceof Player) {
				final Player player = (Player) object;
				final LoginInitDiagnostics diagnostics = new LoginInitDiagnostics(player.getName());
				try {
					playersRmText.add(player);

					long stepStartNanos = System.nanoTime();
					PlayerTransformer.placePlayerIntoWorldOnLogin(object, player);
					PlayerTransformer.placeSheepAndPetIntoWorld(player);
					player.notifyWorldAboutChanges();
					diagnostics.placement(System.nanoTime() - stepStartNanos);

					stepStartNanos = System.nanoTime();
					StendhalRPAction.transferContent(player);
					diagnostics.transfer(System.nanoTime() - stepStartNanos);

					stepStartNanos = System.nanoTime();
					getOnlinePlayers().add(player);
					player.removeAwayStatus();
					if (!player.isGhost()) {
						notifyOnlineStatus(true, player);
						final DBCommand command = new SetOnlineStatusCommand(player.getName(), true);
						DBCommandQueue.get().enqueue(command);
					}
					updatePlayerNameListForPlayersOnLogin(player);
					diagnostics.online(System.nanoTime() - stepStartNanos);

					stepStartNanos = System.nanoTime();
					final String[] params = {};
					new GameEvent(player.getName(), "login", params).raise();
					SingletonRepository.getLoginNotifier().onPlayerLoggedIn(player);
					TutorialNotifier.login(player);
					diagnostics.listeners(System.nanoTime() - stepStartNanos);

					stepStartNanos = System.nanoTime();
					applyAdminLevel(player);
					diagnostics.admin(System.nanoTime() - stepStartNanos);

					stepStartNanos = System.nanoTime();
					welcome(player);
					diagnostics.welcome(System.nanoTime() - stepStartNanos);

					stepStartNanos = System.nanoTime();
					if (player.has("outfit_expire_age")) {
						final int expire = player.getInt("outfit_expire_age") - player.getAge();
						final ExpireOutfit expireOutfit = new ExpireOutfit(player.getName());
						SingletonRepository.getTurnNotifier().dontNotify(expireOutfit);
						SingletonRepository.getTurnNotifier().notifyInSeconds(Math.max(0, expire * 60), expireOutfit);
					}
					diagnostics.outfit(System.nanoTime() - stepStartNanos);
					return true;
				} finally {
					diagnostics.logIfSlow(logger);
				}
			} else {
				logger.error("onInit: object is not an instance of Player: " + object, new Throwable());
				return false;
			}
		} catch (final Exception e) {
			final String id;
			if (object != null) {
				id = object.get("#db_id");
			} else {
				id = "<object is null>";
			}
			logger.error("There has been a severe problem loading player " + id, e);
			return false;
		}
	}

	static void welcome(final Player player) {
		final String msg = cachedWelcomeMessage;
		if (msg != null) {
			player.sendPrivateText(NotificationType.SERVER, msg);
		}
	}

	@Override
	public synchronized boolean onExit(final RPObject object) {
		return onLogout(object, "logout");
	}

	private boolean onLogout(final RPObject object, String reason) {
		if (object instanceof Player) {
			try {
				final Player player = (Player) object;

				Pair<RPEntity, Entity> entry = removedKilled(player);
				if (entry != null) {
					logger.info(object.get("name") + " logged out shortly before death: Killing it now :)");
					entry.first().onDead(entry.second());
				}

				if (!player.isGhost()) {
					notifyOnlineStatus(false, player);
				}
				updatePlayerNameListForPlayersOnLogout(player);

				Player.destroy(player);
				try {
					SingletonRepository.getRPWorld().getInstanceZoneManager().releaseMember(player.getName());
				} catch (final Exception e) {
					logger.warn("Unable to release instance-zone memberships for " + player.getName(), e);
				}
				getOnlinePlayers().remove(player);

				DBCommand command = new SetOnlineStatusCommand(player.getName(), false);
				DBCommandQueue.get().enqueue(command);

				new GameEvent(player.getName(), "logout", reason).raise();
				logger.debug("removed player " + player);

				SingletonRepository.getLogoutNotifier().onPlayerLoggedOut(player);
				return true;
			} catch (final Exception e) {
				logger.error("error in onExit", e);
				return true;
			}
		} else {
			logger.error("object is no Player, but: " + object, new Throwable());
			return true;
		}
	}

	@Override
	public synchronized void onTimeout(final RPObject object) {
		onLogout(object, "timeout");
	}

	@Override
	public AccountResult createAccount(final String username, final String password, final String email) {
		final AccountCreator creator = new AccountCreator(username, password, email);
		return creator.create();
	}

	@Override
	public AccountResult createAccountWithToken(String username, String tokenType, String token) {
		return null;
	}

	@Override
	public CharacterResult createCharacter(final String username, final String character, final RPObject template) {
		final CharacterCreator creator = new CharacterCreator(username, character, template);
		return creator.create();
	}

	public RPServerManager getRPManager() {
		return rpman;
	}

	public void tellAllPlayers(NotificationType notificationType, final String message) {
		onlinePlayers.tellAllOnlinePlayers(notificationType, message);
	}

	/** Broadcast game-authored dialogue per recipient; human messages use tellAllPlayers unchanged. */
	public void tellAllPlayersTranslated(final NotificationType notificationType, final String message) {
		onlinePlayers.forAllPlayersExecute(new Task<Player>() {
			@Override public void execute(final Player player) {
				player.sendPrivateText(notificationType,
						games.stendhal.common.Translation.getText(player.getLanguage(), message));
			}
		});
	}

	public void sendMessageToSupporters(final String message) {
		getOnlinePlayers().forFilteredPlayersExecute(
				new Task<Player>() {
					@Override
					public void execute(final Player player) {
						player.sendPrivateText(NotificationType.SUPPORT, message);
						player.notifyWorldAboutChanges();
					}
				},
				new FilterCriteria<Player>() {
					@Override
					public boolean passes(final Player p) {
						return p.getAdminLevel() >= AdministrationAction.REQUIRED_ADMIN_LEVEL_FOR_SUPPORT;
					}
				});
		logger.log(Level.toLevel(System.getProperty("stendhal.support.loglevel"), Level.DEBUG), message);
	}

	public void sendMessageToSupporters(final String source, final String message) {
		final String text = source + " zapytał ADMINISTRATORÓW: " + message;
		sendMessageToSupporters(text);
	}

	public static int getAmountOfOnlinePlayers() {
		return SingletonRepository.getRuleProcessor().onlinePlayers.size();
	}

	public void notifyOnlineStatus(final boolean isOnline, final Player playerToNotifyAbout) {
		if (instance != null) {
			if (isOnline) {
				SingletonRepository.getRuleProcessor().getOnlinePlayers().forAllPlayersExecute(new Task<Player>() {
					@Override
					public void execute(final Player player) {
						player.notifyOnline(playerToNotifyAbout.getName());
					}
				});
			} else {
				SingletonRepository.getRuleProcessor().getOnlinePlayers().forAllPlayersExecute(new Task<Player>() {
					@Override
					public void execute(final Player player) {
						player.notifyOffline(playerToNotifyAbout.getName());
					}
				});
			}
		}
	}

	private void updatePlayerNameListForPlayersOnLogin(final Player playerToNotifyAbout) {
		SingletonRepository.getRuleProcessor().getOnlinePlayers().forAllPlayersExecute(new Task<Player>() {
			@Override
			public void execute(final Player player) {
				if (playerToNotifyAbout.isGhost()) {
					playerToNotifyAbout.addEvent(new PlayerLoggedOnEvent(player.getName()));
					playerToNotifyAbout.notifyWorldAboutChanges();
					if (player.isGhost() && (player != playerToNotifyAbout)) {
						player.addEvent(new PlayerLoggedOnEvent(playerToNotifyAbout.getName()));
						player.notifyWorldAboutChanges();
					}
				} else {
					player.addEvent(new PlayerLoggedOnEvent(playerToNotifyAbout.getName()));
					player.notifyWorldAboutChanges();
					if (!player.isGhost() && (player != playerToNotifyAbout)) {
						playerToNotifyAbout.addEvent(new PlayerLoggedOnEvent(player.getName()));
						playerToNotifyAbout.notifyWorldAboutChanges();
					}
				}
			}
		});
	}

	private void updatePlayerNameListForPlayersOnLogout(final Player playerToNotifyAbout) {
		SingletonRepository.getRuleProcessor().getOnlinePlayers().forAllPlayersExecute(new Task<Player>() {
			@Override
			public void execute(final Player player) {
				// Match login visibility: a hidden player's departure must not reveal
				// their presence to recipients who cannot see their login either.
				if (playerToNotifyAbout.isGhost() && !player.isGhost()) {
					return;
				}
				player.addEvent(new PlayerLoggedOutEvent(playerToNotifyAbout.getName()));
				player.notifyWorldAboutChanges();
			}
		});
	}

	public void removeZone(final StendhalRPZone zone) {
		zonesToRemove.add(zone);
	}

	public static void setWelcomeMessage(String msg) {
		StendhalRPRuleProcessor.welcomeMessage = msg;
		StendhalRPRuleProcessor.cachedWelcomeMessage = msg;
	}

	public void logGameEvent(GameEvent gameEvent) {
		this.logGameEvent(gameEvent.getSource(), gameEvent.getEvent(), gameEvent.getParams());
	}

	public void logGameEvent(String source, String event, String... params) {
		this.gameEvents.add(new marauroa.server.game.rp.GameEvent(source, event, params));
		if (this.gameEvents.size() == 1) {
			TurnNotifier.get().notifyInSeconds(1, new TurnListener() {
				@Override
				public void onTurnReached(int currentTurn) {
					DBCommand command = new LogGameEventCommand(gameEvents);
					gameEvents.clear();
					DBCommandQueue.get().enqueue(command, DBCommandPriority.LOW);
				}
			});
		}
	}

	@Override
	public String getMimeTypeForResource(String resource) {
		if (resource.endsWith(".tmx")) {
			return "text/xml";
		} else if (resource.endsWith(".tmx")) {
			return "audio/ogg";
		} else if (resource.endsWith(".png")) {
			return "image/png";
		}
		return null;
	}

	@Override
	public InputStream getResource(String resource) {
		if (resource == null || resource.contains("..") || resource.indexOf(':') >= 0
				|| resource.indexOf('\\') >= 0 || resource.contains("//")) {
			return null;
		}
		if (resource.startsWith("/data/")) {
			final int slash = resource.indexOf('/', 6);
			if (slash < 0 || !PUBLIC_DATA_DIRECTORIES.contains(resource.substring(6, slash))) {
				return null;
			}
		} else if (resource.startsWith("/tileset/")) {
			resource = "/tiled" + resource;
		} else if (!resource.startsWith("/tiled/")) {
			return null;
		}
		return StendhalRPRuleProcessor.class.getClassLoader().getResourceAsStream(resource.substring(1));
	}
}
