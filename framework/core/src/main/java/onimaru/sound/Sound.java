package onimaru.sound;

import java.util.ArrayList;
import java.util.List;

/** A short sound of one or more notes. */
public record Sound(List<Note> notes) {
    /** One of the game's sounds, or one from a resource pack. {@code after} is how many ticks into the sound it starts; a tick is 1/20 of a second. */
    public record Note(String id, float volume, float pitch, int after) {
        public Note {
            if (!id.matches("([a-z0-9_.-]+:)?[a-z0-9_./-]+")) throw new IllegalArgumentException("Not a sound name: \"" + id + "\". Write it like block.note_block.harp.");
            if (volume < 0 || volume > 1) throw new IllegalArgumentException("A menu sound's volume must be 0 to 1, not " + volume + ".");
            if (pitch < .5 || pitch > 2) throw new IllegalArgumentException("A pitch must be 0.5 to 2, not " + pitch + ".");
        }
    }

    public static final Sound NONE = new Sound(List.of());

    public Sound { notes = List.copyOf(notes); }

    public static Sound of(String id, double volume, double pitch) { return new Sound(List.of(new Note(id, (float) volume, (float) pitch, 0))); }

    /** Adds a note, this many ticks after the one before it. */
    public Sound then(int ticks, String id, double volume, double pitch) {
        var all = new ArrayList<>(notes);
        all.add(new Note(id, (float) volume, (float) pitch, (notes.isEmpty() ? 0 : notes.getLast().after) + ticks));
        return new Sound(all);
    }
}
