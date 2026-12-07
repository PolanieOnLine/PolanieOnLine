/* Copyright (C) 2026 - PolanieOnLine; GPL version 2 or later. */
package games.stendhal.server.maps.quests.mithrilring;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Set;
import org.apache.log4j.Logger;
import games.stendhal.common.Direction;
import games.stendhal.server.core.engine.SingletonRepository;
import games.stendhal.server.core.engine.Spot;
import games.stendhal.server.core.engine.StendhalRPZone;
import games.stendhal.server.core.events.TurnListener;
import games.stendhal.server.core.events.TurnNotifier;
import games.stendhal.server.core.events.UseListener;
import games.stendhal.server.core.events.ZoneEnterExitListener;
import games.stendhal.server.core.pathfinder.FixedPath;
import games.stendhal.server.core.pathfinder.Node;
import games.stendhal.server.core.pathfinder.Path;
import games.stendhal.server.core.rp.StendhalRPAction;
import games.stendhal.server.core.rule.damage.ArmorPoolService;
import games.stendhal.server.core.rule.damage.ArmorPoolService.DamageResult;
import games.stendhal.server.entity.Entity;
import games.stendhal.server.entity.Killer;
import games.stendhal.server.entity.RPEntity;
import games.stendhal.server.entity.creature.Creature;
import games.stendhal.server.entity.creature.DomesticAnimal;
import games.stendhal.server.entity.item.Corpse;
import games.stendhal.server.entity.item.Item;
import games.stendhal.server.entity.mapstuff.area.AreaEntity;
import games.stendhal.server.entity.mapstuff.portal.Teleporter;
import games.stendhal.server.entity.player.Player;
import games.stendhal.server.entity.status.PoisonStatus;
import games.stendhal.server.entity.status.BleedingStatus;
import marauroa.common.game.IRPZone;
import marauroa.common.game.RPObject;
import marauroa.server.game.rp.InstanceScope;
import marauroa.server.game.rp.InstanceZoneDescriptor;
import marauroa.server.game.rp.InstanceZoneFactory;

/** A cooperative room built from the existing forge, independent of Hogart. */
public final class MithrilRingWorkshop {
	public static final String PUBLIC_ZONE = "-2_orril_dwarf_mine";
	public static final String TEMPLATE = "-3_orril_dwarf_blacksmith";
	public static final int ENTRY_X = 36, ENTRY_Y = 103, TRACE_X = 35, TRACE_Y = 103;
	public static final int RETURN_X = 36, RETURN_Y = 104;
	private static final Logger LOG = Logger.getLogger(MithrilRingWorkshop.class);
	private static Room current;

	private MithrilRingWorkshop() { }

	public static void register(StendhalRPZone mine) {
		if (mine == null || !PUBLIC_ZONE.equals(mine.getName())) return;
		for (Entity entity : mine.getEntitiesOfClass(WorkshopProp.class))
			if (((WorkshopProp) entity).kind == Kind.DOOR) return;
		mine.add(new WorkshopProp(Kind.TRACE, null, TRACE_X, TRACE_Y));
		mine.add(new WorkshopProp(Kind.DOOR, null, ENTRY_X, ENTRY_Y));
	}

	enum Kind { TRACE, DOOR, VENT, CHEST }

	static final class WorkshopProp extends AreaEntity implements UseListener {
		final Kind kind;
		private final Room room;

		WorkshopProp(Kind kind, Room room, int x, int y) {
			super(1, 1);
			this.kind = kind; this.room = room;
			setRPClass("block"); put("type", "block"); put("class", "questuseable");
			put("name", getDescriptionName()); put("z", 8000);
			put("tileset", kind == Kind.DOOR ? "building/door/closed" :
					kind == Kind.TRACE ? "item/documents/book" :
					kind == Kind.CHEST ? "item/chest/small" : "object/radan_mine_mechanisms");
			put("tile_index", kind == Kind.TRACE ? 2 : 0);
			put("tileset_columns", kind == Kind.DOOR ? 1 : 2);
			setResistance(0); setCursor("ACTIVITY");
			setMenu(kind == Kind.DOOR ? "Wejdź|Użyj" : kind == Kind.VENT
					? "Odetnij powietrze|Użyj" : "Sprawdź|Użyj");
			setDescription(kind == Kind.TRACE
					? "Oto zatarty znak na kartce. Obrys przypomina znak dawnych krasnoludzkich warsztatów."
					: kind == Kind.DOOR ? "Oto drzwi starego warsztatu. Na metalu widać znak taki jak na odrysie."
					: kind == Kind.VENT ? "Oto zawór miecha. Zamknięcie odetnie powietrze podtrzymujące osłonę strażnika."
					: "Oto skrzynka warsztatowa. Każdy uczestnik wyprawy może odnaleźć w niej własną kartkę i odcisk pieczęci.");
			setPosition(x, y);
		}

		@Override public String getDescriptionName() {
			return kind == Kind.TRACE ? "znak warsztatu" : kind == Kind.DOOR ? "drzwi starego warsztatu"
					: kind == Kind.VENT ? "zawór miecha" : "skrzynka warsztatowa";
		}

		@Override public boolean onUsed(RPEntity user) {
			if (!(user instanceof Player) || getZone() == null || user.getZone() != getZone()) return false;
			Player player = (Player) user;
			if (!player.nextTo(this)) { player.sendPrivateText("Musisz podejść bliżej."); return false; }
			if (kind == Kind.TRACE) {
				player.sendPrivateText(MithrilRingProgress.canEnterWorkshop(player)
						? "Znak zgadza się z odrysem. Drzwi obok prowadzą do starego warsztatu. Możesz zabrać pomocników."
						: "To znak starego warsztatu. Najpierw zbadaj fragment schematu i zdobądź jego odrys.");
				return true;
			}
			if (kind == Kind.DOOR) return enter(player, getZone());
			if (room == null || !room.present(player)) return false;
			if (kind == Kind.VENT) return room.cutAir(player);
			player.sendPrivateText(MithrilRingProgress.collectWorkshopSpoils(player));
			return true;
		}
	}

	private static boolean enter(Player player, StendhalRPZone mine) {
		boolean eligible = MithrilRingProgress.canEnterWorkshop(player);
		if (current != null && (current.outside != mine || current.closed)) current = null;
		if (!eligible && (current == null || current.members.isEmpty() || current.won)) {
			player.sendPrivateText("Drzwi są zamknięte. Pomocnik może wejść, kiedy uczestnik zadania otworzy warsztat.");
			return false;
		}
		Room room = current;
		try {
			final Room[] created = new Room[1];
			StendhalRPZone zone = (StendhalRPZone) SingletonRepository.getRPWorld().getInstanceZoneManager().acquire(
					TEMPLATE, "mithril_ring_workshop", InstanceScope.group("mithril-ring-workshop"),
					player.getName(), new InstanceZoneFactory() {
						@Override public IRPZone create(InstanceZoneDescriptor descriptor) {
							created[0] = new Room(mine, descriptor.getRuntimeZoneIdString());
							return created[0].zone;
						}
						@Override public void destroy(InstanceZoneDescriptor descriptor, IRPZone zone) {
							if (created[0] != null) created[0].dispose();
						}
					});
			if (created[0] != null) current = room = created[0];
			if (room == null || room.zone != zone) throw new IllegalStateException("Missing shared workshop");
			room.members.add(player);
			if (!player.teleport(zone, 6, 9, Direction.RIGHT, player)) {
				room.members.remove(player);
				SingletonRepository.getRPWorld().getInstanceZoneManager().release(zone.getID(), player.getName());
				return false;
			}
			room.schedule();
			player.sendPrivateText("Strażnik czerpie siłę z miecha. Rozbij osłonę, a gdy zacznie się wycofywać, odetnij powietrze zaworem przy palenisku. Po walce zajrzyj do skrzynki.");
			return true;
		} catch (Exception exception) {
			LOG.error("Cannot enter mithril ring workshop", exception);
			player.sendPrivateText("Drzwi się zacięły. Spróbuj ponownie za chwilę.");
			return false;
		}
	}

	static final class Room implements ZoneEnterExitListener, TurnListener {
		final StendhalRPZone outside, zone;
		final Set<Player> members = Collections.newSetFromMap(new IdentityHashMap<Player, Boolean>());
		final Set<Player> participants = Collections.newSetFromMap(new IdentityHashMap<Player, Boolean>());
		final Guardian guardian;
		boolean won, closed, scheduled;
		int victoryTurns;

		Room(StendhalRPZone outside, String id) {
			this.outside = outside;
			StendhalRPZone template = SingletonRepository.getRPWorld().getZone(TEMPLATE);
			if (template == null) throw new IllegalStateException("Missing existing dwarf forge");
			zone = new StendhalRPZone(id, template);
			zone.setPublicAccessible(false); zone.setMoveToAllowed(false); zone.disallowIn();
			zone.getAttributes().putAll(template.getAttributes().toMap());
			zone.getAttributes().put("runtime_zone", id);
			zone.getAttributes().put("readable_name", "Stary warsztat krasnoludów");
			AreaEntity admission = new AreaEntity(32, 32) {
				@Override public boolean isObstacle(Entity entity) {
					return entity instanceof Player && !members.contains(entity);
				}
			};
			admission.hide(); zone.add(admission);
			Teleporter exit = new Teleporter(new Spot(outside, RETURN_X, RETURN_Y));
			exit.setPosition(5, 9); zone.add(exit);
			zone.add(new WorkshopProp(Kind.VENT, this, 23, 8));
			zone.add(new WorkshopProp(Kind.CHEST, this, 17, 13));
			guardian = new Guardian(this, SingletonRepository.getEntityManager().getCreature("krasnal strażnik"));
			guardian.setPosition(18, 12); zone.add(guardian);
			zone.addZoneEnterExitListener(this);
		}

		boolean present(Player player) {
			return !closed && members.contains(player) && player.getZone() == zone
					&& zone.getPlayers().contains(player) && player.getHP() > 0 && !player.isDisconnected();
		}

		void participate(Entity attacker) {
			Player player = attacker instanceof Player ? (Player) attacker
					: attacker instanceof DomesticAnimal ? ((DomesticAnimal) attacker).getOwner() : null;
			if (player != null && present(player)) participants.add(player);
		}

		boolean cutAir(Player player) {
			if (won) { player.sendPrivateText("Miech już zamilkł. Sprawdź skrzynkę warsztatową."); return false; }
			if (guardian.airCut) { player.sendPrivateText("Zawór jest już zamknięty. Dopływ powietrza został odcięty."); return false; }
			if (!guardian.retreating) {
				player.sendPrivateText("Strażnik osłania dopływ. Najpierw rozbij jego osłonę, żeby wycofał się pod miech."); return false;
			}
			participate(player);
			guardian.airCut = true; guardian.setArmorHP(0);
			guardian.clearPath(); guardian.stop(); guardian.notifyWorldAboutChanges();
			broadcast("Zawór zamknięty. Miech gaśnie, a osłona strażnika nie zdoła się już odnowić. Teraz możecie go pokonać.");
			return true;
		}

		void victory() {
			if (won || closed || !guardian.airCut) return;
			won = true;
			for (Player player : new ArrayList<>(participants))
				if (present(player) && player.nextTo(guardian, 8)
						&& MithrilRingProgress.canEnterWorkshop(player)) {
					MithrilRingProgress.markWorkshopVictory(player);
					player.sendPrivateText("Strażnik upadł. W skrzynce przy południowej ścianie czeka twoja kartka i odcisk pieczęci. Możesz odebrać je także po powrocie.");
				}
			broadcast("Strażnik warsztatu znieruchomiał. Sprawdźcie skrzynkę, a potem wyjdźcie schodami na zachodzie.");
		}

		void broadcast(String message) {
			for (Player player : members) if (present(player)) player.sendPrivateText(message);
		}

		void schedule() {
			if (!closed && !scheduled) { scheduled = true; TurnNotifier.get().notifyInTurns(3, this); }
		}

		@Override public void onTurnReached(int turn) {
			scheduled = false;
			if (closed || members.isEmpty()) return;
			if (won && ++victoryTurns >= 60) {
				broadcast("Warsztat cichnie. Wracacie do kopalni. Zdobyte prawo do kartki i odcisku pozostaje zapisane.");
				for (Player player : new ArrayList<>(members))
					if (present(player)) player.teleport(outside, RETURN_X, RETURN_Y, Direction.DOWN, player);
			}
			schedule();
		}

		@Override public void onEntered(RPObject object, StendhalRPZone currentZone) { }

		@Override public void onExited(RPObject object, StendhalRPZone currentZone) {
			if (!(object instanceof Player) || !members.remove(object)) return;
			Player player = (Player) object;
			participants.remove(player);
			player.put("zoneid", PUBLIC_ZONE); player.put("x", RETURN_X); player.put("y", RETURN_Y);
			if (members.isEmpty()) evacuate();
			try {
				SingletonRepository.getRPWorld().getInstanceZoneManager().release(zone.getID(), player.getName());
			} catch (Exception exception) {
				LOG.error("Cannot release workshop membership for " + player.getName(), exception);
			}
		}

		private void evacuate() {
			List<Entity> belongings = new ArrayList<>();
			for (RPObject object : zone)
				if (object instanceof Item || object instanceof Corpse || object instanceof DomesticAnimal)
					belongings.add((Entity) object);
			for (Entity entity : belongings) {
				boolean moved = entity instanceof Corpse ? ((Corpse) entity).relocateTo(outside, RETURN_X, RETURN_Y)
						: StendhalRPAction.placeat(outside, entity, RETURN_X, RETURN_Y);
				if (!moved) {
					if (entity instanceof DomesticAnimal) {
						DomesticAnimal animal = (DomesticAnimal) entity;
						animal.stopAttack(); animal.clearPath(); animal.stop();
					}
					zone.remove(entity); entity.setPosition(RETURN_X, RETURN_Y); outside.add(entity);
				}
			}
		}

		void dispose() {
			closed = true; TurnNotifier.get().dontNotify(this); scheduled = false;
			for (Entity entity : new ArrayList<>(zone.getEntitiesOfClass(Guardian.class))) zone.remove(entity);
			members.clear(); participants.clear();
			if (current == this) current = null;
		}
	}

	static final class Guardian extends Creature {
		final Room room;
		boolean retreating, airCut;
		private int regenerationTurns;

		Guardian(Room room, Creature template) {
			super(template);
			this.room = room;
			clearDropItemList(); setXP(0);
			setName("strażnik starego warsztatu");
			setDescription("Oto strażnik starego warsztatu. Powietrze z miecha odbudowuje jego metalową osłonę.");
			setLevel(150); setAtk(540); setDef(75); setRatk(0); initHP(4800); initArmorHP(3000);
			setBaseSpeed(0.45); setMovementRange(12);
			LinkedHashMap<String, String> ai = new LinkedHashMap<>();
			ai.put("offensive", ""); ai.put("human", ""); ai.put("brave", ""); ai.put("no_elite", "");
			setAIProfiles(ai);
		}

		@Override public Creature getNewInstance() { return new Guardian(room, this); }
		@Override protected void dropItemsOn(Corpse corpse) { }
		@Override protected void rewardKillers(int oldXP) { }
		@Override protected void rewardKillerAnimals(int oldXP) { }
		@Override public void setIdle() { clearPath(); stopAttack(); stop(); }

		@Override public List<RPEntity> getEnemyList() {
			List<RPEntity> enemies = new ArrayList<>();
			for (Player player : room.members) if (room.present(player) && player.nextTo(this, 8)) enemies.add(player);
			return enemies;
		}

		@Override public DamageResult receiveCombatDamage(Entity attacker, int amount, double multiplier) {
			if (room.closed || room.won || getHP() <= 0) return DamageResult.NONE;
			if (airCut) {
				if (amount > 0) room.participate(attacker);
				return super.receiveCombatDamage(attacker, amount, multiplier);
			}
			DamageResult result = ArmorPoolService.resolve(this, amount, multiplier, false).withMaximumHealthDamage(0);
			if (result.getArmorDamage() > 0) {
				room.participate(attacker);
				setArmorHP(getArmorHP() - result.getArmorDamage());
				if (getArmorHP() == 0 && !retreating) retreat();
				notifyWorldAboutChanges();
			}
			return result;
		}

		@Override public void onHealthDamaged(Entity attacker, int damage) {
			if (airCut && !room.won && damage > 0) {
				room.participate(attacker); super.onHealthDamaged(attacker, damage);
			}
		}

		@Override public int damage(int amount, Killer attacker) {
			if (!airCut || room.won) return 0;
			Entity source = attacker instanceof Entity ? (Entity) attacker
					: attacker instanceof PoisonStatus ? ((PoisonStatus) attacker).getSource()
					: attacker instanceof BleedingStatus ? ((BleedingStatus) attacker).getSource() : null;
			if (amount > 0) room.participate(source);
			return super.damage(amount, attacker);
		}

		private void retreat() {
			retreating = true; stopAttack(); clearPath(); stop();
			retreatPath();
			room.broadcast("Osłona pękła! Strażnik wycofuje się pod miech na północnym wschodzie. Zamknijcie zawór przy palenisku, zanim znów odbuduje osłonę.");
		}

		private void retreatPath() {
			List<Node> path = Path.searchPath(this, 21, 8);
			if (path != null && !path.isEmpty()) setPath(new FixedPath(path, false));
		}

		@Override public void logic() {
			if (room.closed || room.won) return;
			if (retreating && !airCut) {
				stopAttack();
				if (getX() == 21 && getY() == 8) {
					clearPath(); stop();
					if (++regenerationTurns % 6 == 0) {
						setArmorHP(getArmorHP() + 300); notifyWorldAboutChanges();
						if (getArmorHP() == getBaseArmorHP()) {
							retreating = false; regenerationTurns = 0;
							room.broadcast("Miech odtworzył osłonę strażnika. Rozbijcie ją jeszcze raz i zamknijcie zawór, gdy się wycofa.");
						}
					}
				} else {
					// Recalculate when a helper has temporarily blocked the aisle.
					if (!hasPath()) retreatPath();
					checkPause(); notifyWorldAboutChanges();
				}
				return;
			}
			super.logic();
		}

		@Override public void onDead(Killer killer, boolean remove) {
			if (!airCut || room.won || room.closed || getHP() > 0) return;
			room.victory();
			super.onDead(killer, remove);
		}
	}
}
