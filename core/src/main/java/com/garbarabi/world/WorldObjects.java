package com.garbarabi.world;

import com.badlogic.gdx.maps.MapLayer;
import com.badlogic.gdx.maps.MapObject;
import com.badlogic.gdx.maps.objects.PointMapObject;
import com.badlogic.gdx.maps.objects.RectangleMapObject;
import com.badlogic.gdx.maps.tiled.TiledMap;
import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.Array;

import java.util.HashMap;
import java.util.Map;

/**
 * Objetos de juego definidos en Tiled, ya convertidos a tiles:
 * puntos "spawn", zonas "tp" (con la propiedad "tp_to" que apunta al id de un spawn) y rectángulos "Interactuable".
 */
public class WorldObjects {
    private static final String TYPE_SPAWN = "spawn";
    private static final String TYPE_TP = "tp";
    private static final String TYPE_INTERACTABLE = "Interactuable";
    private static final String TP_TO_PROPERTY = "tp_to";

    /** Objeto con el que el jugador puede interactuar. El nombre sirve de clave para su diálogo. */
    public static final class Interactable {
        public final String name;
        public final Rectangle area;
        private final boolean autoAdvance;  // true: todos los comentarios seguidos; false: uno por interacción
        private final boolean repeatLast;   // true: al llegar al último comentario, se repite siempre ese
        private int next;                   // próximo comentario (solo con autoAdvance = false)
        private boolean finished;           // ya se mostró el último comentario al menos una vez

        Interactable(String name, Rectangle area, boolean autoAdvance, boolean repeatLast) {
            this.name = name;
            this.area = area;
            this.autoAdvance = autoAdvance;
            this.repeatLast = repeatLast;
        }

        /** Comentarios que se muestran en esta interacción. Al agotarse, vuelve al primero (o repite el último con repeatLast). */
        public String[] nextDialogue(String[] lines) {
            if (lines.length == 0) return lines;
            int last = lines.length - 1;
            if (autoAdvance) {
                if (repeatLast && finished) return new String[] {lines[last]};
                finished = true;
                return lines;
            }
            int index = Math.min(next, last);
            if (index == last) {
                finished = true;
                next = repeatLast ? last : 0;
            } else {
                next = index + 1;
            }
            return new String[] {lines[index]};
        }
    }

    /** Zona que lleva al jugador a otro punto del mapa. */
    public static final class Teleport {
        public final String name;
        public final Rectangle area;
        public final Vector2 destination;  // punto de aparición, en tiles
        public final boolean stopPlayer;   // true: al llegar se ignoran las teclas que seguían apretadas

        Teleport(String name, Rectangle area, Vector2 destination, boolean stopPlayer) {
            this.stopPlayer = stopPlayer;
            this.name = name;
            this.area = area;
            this.destination = destination;
        }
    }

    private final Map<String, Vector2> spawnsByName = new HashMap<>();
    private final Array<Interactable> interactables = new Array<>();
    private final Array<Teleport> teleports = new Array<>();

    public WorldObjects(TiledMap map, float unitsPerPixel) {
        Map<MapObject, Vector2> spawnsByObject = new java.util.IdentityHashMap<>();
        Map<Integer, Vector2> spawnsById = new HashMap<>();
        Array<MapObject> tpObjects = new Array<>();

        for (MapLayer layer : map.getLayers()) {
            for (MapObject object : layer.getObjects()) {
                String type = typeOf(object);
                if (TYPE_SPAWN.equals(type) && object instanceof PointMapObject) {
                    PointMapObject p = (PointMapObject) object;
                    Vector2 point = new Vector2(p.getPoint()).scl(unitsPerPixel);
                    spawnsByName.put(object.getName(), point);
                    spawnsByObject.put(object, point);
                    Integer id = object.getProperties().get("id", Integer.class);
                    if (id != null) spawnsById.put(id, point);
                } else if (TYPE_TP.equals(type) && object instanceof RectangleMapObject) {
                    tpObjects.add(object);
                } else if (TYPE_INTERACTABLE.equals(type) && object instanceof RectangleMapObject) {
                    interactables.add(new Interactable(object.getName(), toTiles(object, unitsPerPixel),
                            booleanProperty(object, "autoadvance", true), booleanProperty(object, "repeatLast", false)));
                }
            }
        }

        // Los teletransportes se resuelven al final: el spawn de destino puede estar definido después.
        for (MapObject object : tpObjects) {
            Object target = object.getProperties().get(TP_TO_PROPERTY);
            Vector2 destination = null;
            if (target instanceof MapObject) {          // libGDX resuelve las propiedades de tipo "object" al propio objeto
                destination = spawnsByObject.get(target);
            } else if (target != null) {                // por si llega como id numérico
                destination = spawnsById.get(Integer.parseInt(String.valueOf(target)));
            }
            if (destination == null) {
                throw new IllegalStateException("El tp '" + object.getName() + "' no apunta a un spawn válido (tp_to=" + target + ")");
            }
            teleports.add(new Teleport(object.getName(), toTiles(object, unitsPerPixel), destination, booleanProperty(object, "stop_player", false)));
        }
    }

    /** Punto de aparición por nombre, en tiles. */
    public Vector2 getSpawn(String name) {
        Vector2 spawn = spawnsByName.get(name);
        if (spawn == null) throw new IllegalArgumentException("No existe el spawn '" + name + "' en el mapa");
        return spawn;
    }

    /** Teletransporte que toca la hitbox, o null. */
    public Teleport findTeleport(Rectangle hitbox) {
        for (Teleport teleport : teleports) {
            if (hitbox.overlaps(teleport.area)) return teleport;
        }
        return null;
    }

    /** Objeto interactuable que toca el área indicada, o null. */
    public Interactable findInteractable(Rectangle probe) {
        for (Interactable interactable : interactables) {
            if (probe.overlaps(interactable.area)) return interactable;
        }
        return null;
    }

    /** Propiedad booleana personalizada de Tiled; si no existe, devuelve el valor por defecto. */
    private static boolean booleanProperty(MapObject object, String name, boolean fallback) {
        Object value = null;
        java.util.Iterator<String> keys = object.getProperties().getKeys();  // sin distinguir mayúsculas: autoAdvance = autoadvance
        while (keys.hasNext()) {
            String key = keys.next();
            if (key.equalsIgnoreCase(name)) value = object.getProperties().get(key);
        }
        return value == null ? fallback : Boolean.parseBoolean(String.valueOf(value));
    }

    private static String typeOf(MapObject object) {
        Object type = object.getProperties().get("type");
        if (type == null) type = object.getProperties().get("class");
        return type == null ? null : String.valueOf(type);
    }

    private static Rectangle toTiles(MapObject object, float unitsPerPixel) {
        Rectangle r = ((RectangleMapObject) object).getRectangle();
        return new Rectangle(r.x * unitsPerPixel, r.y * unitsPerPixel, r.width * unitsPerPixel, r.height * unitsPerPixel);
    }
}
