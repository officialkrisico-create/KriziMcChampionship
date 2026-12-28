package nl.kmc.core.service;

import nl.kmc.core.domain.KMCPlayer;

import java.util.Optional;
import java.util.UUID;

/** Looks up a player known to KMC (name, team, scores). KMCCore provides it; the result is a copy of that moment. */
@FunctionalInterface
public interface PlayerDirectory {

    Optional<KMCPlayer> get(UUID uuid);
}
