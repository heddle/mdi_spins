package edu.cnu.mdi.spins.model;

/**
 * The spin of the spin-1/2 atoms in a beam, as a point in the Bloch sphere. It
 * is on the surface if they are all in one state, and nearer the center the more
 * mixed they are.
 *
 * @param share the fraction of all atoms that are in the beam
 */
public record Polarization(double share, double x, double y, double z) {

    public double length() {
        return Math.sqrt(x * x + y * y + z * z);
    }

    /** The component along a direction. */
    public double along(Direction n) {
        return Math.sin(n.theta()) * (x * Math.cos(n.phi()) + y * Math.sin(n.phi())) + z * Math.cos(n.theta());
    }
}
