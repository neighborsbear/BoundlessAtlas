package net.mehvahdjukaar.moonlight.api.map;
import java.util.Map;
import net.mehvahdjukaar.moonlight.api.map.decoration.MLMapMarker;
public record MLMapDecorationsComponent(Map<String, MLMapMarker<?>> decorations) {}
