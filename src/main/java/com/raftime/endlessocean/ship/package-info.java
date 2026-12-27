/**
 * Ships. A ship is a structure of Sable (its blocks) and a {@link com.raftime.endlessocean.ship.Vessel} (its record) under
 * the same id. All of this runs on the server thread; clients only get a summary (net.Net.Ship).
 *
 * <h2>Finding ships</h2>
 * {@link com.raftime.endlessocean.ship.Fleet}: {@code Fleet.of(level)} holds every vessel of a dimension.
 * {@code get(id)}, {@code Fleet.at(level, blockPos)}, {@code Fleet.under(entity)}, {@code near(level, point, reach)},
 * {@code ownedBy(player)}. A vessel may be known but not loaded: {@code vessel.sub(level)} is null then. {@code vessel.at}
 * and {@code vessel.yaw} stay valid while it is away. {@code vessel.crew} lists the players aboard this tick.
 *
 * <h2>Making and ending ships</h2>
 * {@link com.raftime.endlessocean.ship.Shipyard}: {@code launch} makes the nine-block raft of the raft core;
 * {@code assemble(level, blocks, core, kind)} turns placed blocks into a vessel (Kind.GHOST for hostile ships, with a raft
 * core among the blocks); {@code afloat(level, vessel, point)} sets it on the water. {@code Flooding.founder} sinks it.
 * A sunk ship is laid on the seabed as ordinary blocks with its chests, and its record is closed: look a vessel up by id
 * again instead of keeping a reference for long.
 *
 * <h2>Work aboard</h2>
 * {@link com.raftime.endlessocean.ship.Crew}: weapons and free places, loading, firing, chests, damaged blocks, holes,
 * repairs, deck positions, moving entities between ships, enemies. A gunner's round: {@code enemies}, {@code freeWeapons},
 * {@code claim} every second or so, {@code load} when empty, {@code covers}, {@code fire(level, weapon, gunner, aimAt(level, enemy))}.
 *
 * <h2>Sailing by code</h2>
 * Set {@code vessel.rudder} (-1 port to 1 starboard; only a CREWED ship's helm returns to the middle by itself), open or
 * close sails through their block entities ({@code vessel.sails}), and {@code ShipControl.toggleAnchor}. A ship needs a wet
 * rudder and way on to turn. {@code vessel.speed()} is the way through the water.
 *
 * <h2>Fittings</h2>
 * {@link com.raftime.endlessocean.ship.Fittings}: the one slot of the ship as a whole (Netherite Reinforced Hull).
 * A menu puts {@code Fittings.slot(level, vessel)} behind a slot whose mayPlace asks {@code canPlaceItem}; without a menu:
 * {@code fit}, {@code strip}, {@code fitted}, {@code armoured}. Ask {@code mayFit(vessel, player)} first. Clients see
 * {@code Net.Ship.plated}.
 *
 * <h2>Upgrades</h2>
 * {@link com.raftime.endlessocean.ship.Upgrades}: papers of four kinds, any number of each, held by the ship. {@code factor(vessel, kind)}
 * is how many times as good as without; {@code add} and {@code take} move papers, {@code bonus(kind, n)} gives the numbers for a display.
 *
 * <h2>Friend and foe</h2>
 * {@link com.raftime.endlessocean.ship.Diplomacy}: {@code owns} (the owner and their FTB team, or vanilla team without that mod), {@code friendly},
 * {@code hostile} (ghosts against all; players' ships that fired on or rammed each other within ten minutes),
 * {@code wrong} (records an attack), {@code mayAttack}. ShipDurability enforces the rule about ships with none of their own people aboard:
 * only Cause.PLAYER harms them. Shots carry the ship they came from, so shots of crew count for its owner.
 *
 * <h2>Physics</h2>
 * {@link com.raftime.endlessocean.ship.Motion} has the forces and no Minecraft in it, so it can be run alone.
 * {@link com.raftime.endlessocean.ship.ShipPhysics} feeds it and hands the result to Sable. Push a ship with
 * {@code impulse} or {@code shove}, any structure at all with {@code push}, and add standing currents with {@code addField}.
 * {@code Ocean.localStorm} raises the waves in one place on both sides.
 */
package com.raftime.endlessocean.ship;
