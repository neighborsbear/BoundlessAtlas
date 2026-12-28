package dev.gigaherz.hudcompass.waypoints;
import java.util.Collection;
import java.util.UUID;
import net.minecraft.world.level.Level;
public class PointsOfInterest {
    public WorldPoints get(Level level) { throw new AssertionError(); }
    public class WorldPoints {
        public Collection<PointInfo<?>> getPoints() { throw new AssertionError(); }
        public void addPoint(PointInfo<?> point) {}
        public void removePoint(UUID id) {}
    }
}
