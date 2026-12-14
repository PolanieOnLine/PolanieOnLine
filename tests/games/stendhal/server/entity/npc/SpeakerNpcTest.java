package games.stendhal.server.entity.npc;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static utilities.SpeakerNPCTestHelper.getReply;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.ErrorCollector;

import games.stendhal.server.core.config.zone.ConfiguratorDescriptor;
import games.stendhal.server.core.engine.SingletonRepository;
import games.stendhal.server.core.engine.StendhalRPWorld;
import games.stendhal.server.core.engine.StendhalRPZone;
import games.stendhal.server.entity.player.Player;
import games.stendhal.server.maps.MockStendlRPWorld;
import utilities.NpcLoader;
import utilities.PlayerTestHelper;

public class SpeakerNpcTest {
	private static final String ZONES_PATH = "/data/conf/zones/stendhal";

	private static final String ZONE_PATH_ADOS = ZONES_PATH + "/ados.xml";
	private static final String ZONE_PATH_AMAZON = ZONES_PATH + "/amazon.xml";
	private static final String ZONE_PATH_ATHOR = ZONES_PATH + "/athor.xml";
	private static final String ZONE_PATH_FADO = ZONES_PATH + "/fado.xml";
	private static final String ZONE_PATH_KALAVAN = ZONES_PATH + "/kalavan.xml";
	private static final String ZONE_PATH_KIKAREUKIN = ZONES_PATH
			+ "/kikareukin.xml";
	private static final String ZONE_PATH_KIRDNEH = ZONES_PATH + "/kirdneh.xml";
	private static final String ZONE_PATH_NALWOR = ZONES_PATH + "/nalwor.xml";
	private static final String ZONE_PATH_ORRIL = ZONES_PATH + "/orril.xml";
	private static final String ZONE_PATH_SEMOS = ZONES_PATH + "/semos.xml";

	private static final String[] ALL_ZONE_PATHS = { ZONE_PATH_ADOS,
			ZONE_PATH_AMAZON, ZONE_PATH_ATHOR, ZONE_PATH_FADO,
			ZONE_PATH_KALAVAN, ZONE_PATH_KIKAREUKIN, ZONE_PATH_KIRDNEH,
			ZONE_PATH_NALWOR, ZONE_PATH_ORRIL, ZONE_PATH_SEMOS };

	private static final String FIRST_PLAYER_NAME = "FirstPlayer";
	private static final String SECOND_PLAYER_NAME = "SecondPlayer";
	private static final String PLEASE_WAIT_MESSAGE = String.format(
			"Proszę zaczekaj %s! Wciąż rozmawiam z %s.", SECOND_PLAYER_NAME,
			FIRST_PLAYER_NAME);

	@Rule
	public final ErrorCollector errors = new ErrorCollector();

	private final List<SpeakerNPC> previousNpcs = new ArrayList<>();
	private StendhalRPWorld world;
	private StendhalRPZone zone;
	private StendhalRPZone previousZone;

	@Before
	public void setUp() {
		world = MockStendlRPWorld.get();
		SingletonRepository.getEntityManager();

		final NPCList npcs = NPCList.get();
		npcs.forEach(previousNpcs::add);
		npcs.clear();

		previousZone = world.getZone("int_semos_house");
		zone = new StendhalRPZone("int_semos_house");
		world.addRPZone(zone);
		final NpcLoader npcLoader = new NpcLoader();
		for (final String zonePath : ALL_ZONE_PATHS) {
			final Collection<ConfiguratorDescriptor> descriptors =
					npcLoader.loadNpcZoneConfiguratorDescriptors(zonePath);
			for (final ConfiguratorDescriptor descriptor : descriptors) {
				descriptor.setup(zone);
			}
		}
	}

	@After
	public void tearDown() {
		if (zone != null) {
			try {
				world.removeZone(zone);
			} finally {
				if (previousZone != null) {
					world.addRPZone(previousZone);
				}
				final NPCList npcs = NPCList.get();
				npcs.clear();
				previousNpcs.forEach(npcs::add);
			}
		}
	}

	@Test
	public void speakingNpcsAskTheNextPlayerToWait() {
		int checked = 0;
		for (final NPC npc : zone.getNPCList()) {
			if (npc instanceof SpeakerNPC) {
				checked++;
				try {
					assertWaitMessage((SpeakerNPC) npc);
				} catch (final AssertionError failure) {
					errors.addError(failure);
				}
			}
		}
		assertTrue("Expected speaking NPCs in the configured zones", checked > 0);
	}

	private void assertWaitMessage(final SpeakerNPC npc) {
		final Player first = PlayerTestHelper.createPlayer(FIRST_PLAYER_NAME);
		final Player second = PlayerTestHelper.createPlayer(SECOND_PLAYER_NAME);
		PlayerTestHelper.registerPlayer(first, zone);
		PlayerTestHelper.registerPlayer(second, zone);
		try {
			npc.listenTo(first, ConversationPhrases.GREETING_MESSAGES.get(0));
			if (npc.isTalking()) {
				npc.listenTo(second, "hi");
				assertTrue(npc.getName() + " stopped the first conversation", npc.isTalking());
				assertEquals(npc.getName(), PLEASE_WAIT_MESSAGE, getReply(npc));
			}
		} finally {
			PlayerTestHelper.removePlayer(second);
			PlayerTestHelper.removePlayer(first);
		}
	}
}
