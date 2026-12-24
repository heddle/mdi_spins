package edu.cnu.mdi.spins.model;

import java.util.Map;

/** The spin of the atoms at every input and output of a spin-1/2 experiment. */
public final class BeamSpins {

    /** An output of a device, or its input if the output is -1. */
    record Place(String device, int output) {
    }

    private final Map<Place, Polarization> spins;

    BeamSpins(Map<Place, Polarization> spins) {
        this.spins = Map.copyOf(spins);
    }

    /** All beams entering a device, joined, or {@code null} if no atoms do. */
    public Polarization entering(String device) {
        return spins.get(new Place(device, -1));
    }

    /** The beam from an output, or {@code null} if it has no atoms. */
    public Polarization leaving(String device, int output) {
        return spins.get(new Place(device, output));
    }
}
