/**
 * Crews of ships and the ghost ships that hunt them. Server side, except {@link com.raftime.endlessocean.crew.CrewClient}.
 *
 * {@link com.raftime.endlessocean.crew.Crews} holds the events and the tick; a {@link com.raftime.endlessocean.crew.Company} is the crew
 * of one ship and hands out the work once a second; a {@link com.raftime.endlessocean.crew.Sailor} walks and works every tick through a
 * goal of its creature. {@link com.raftime.endlessocean.crew.Rules} answers every question of friend, foe and PvP.
 * {@link com.raftime.endlessocean.crew.Echoes} is the only class that knows the optional Echo Warrior mod, by entity type and reflection.
 * {@link com.raftime.endlessocean.crew.Ghosts} sails the hostile ships that {@link com.raftime.endlessocean.crew.GhostYard} builds.
 *
 * Creatures are never searched for in the whole level: only inside the bounds of ships with people or crew aboard, once a second.
 */
package com.raftime.endlessocean.crew;
