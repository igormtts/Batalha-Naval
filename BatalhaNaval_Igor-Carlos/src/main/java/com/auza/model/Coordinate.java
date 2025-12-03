package com.auza.model;

import java.io.Serializable;
import java.util.Objects;

public class Coordinate implements Serializable {
    private int x;
    private int y;

    public Coordinate() {}

    public Coordinate(int x, int y) { this.x = x; this.y = y; }
    public int getX() { return x; }
    public int getY() { return y; }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Coordinate)) return false;
        Coordinate c = (Coordinate) o;
        return x == c.x && y == c.y;
    }

    @Override
    public int hashCode() {
        return Objects.hash(x,y);
    }

    @Override
    public String toString() { return "(" + x + "," + y + ")"; }
}
