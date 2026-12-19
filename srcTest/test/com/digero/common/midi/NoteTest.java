package com.digero.common.midi;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;

import org.junit.jupiter.api.Test;

class NoteTest {
	@Test
	void resolvesEveryMidiId() {
		for (int id = 0; id <= 127; id++) {
			Note note = Note.fromId(id);
			assertNotNull(note, "Missing MIDI ID " + id);
			assertEquals(id, note.id);
		}
	}

	@Test
	void prefersSharpsForEnharmonicMidiIds() {
		for (Note note : Note.values()) {
			if (note.isSharp())
				assertSame(note, Note.fromId(note.id), note.name());
		}
	}

	@Test
	void preservesAbcSpellingForEveryNote() {
		for (Note note : Note.values())
			assertSame(note, Note.fromAbc(note.abc), note.name());
	}

	@Test
	void resolvesRestByIdAndAbc() {
		assertSame(Note.REST, Note.fromId(-1));
		assertSame(Note.REST, Note.fromAbc("z"));
	}

	@Test
	void returnsNullForUnknownInputs() {
		assertNull(Note.fromId(-2));
		assertNull(Note.fromId(128));
		assertNull(Note.fromAbc(""));
		assertNull(Note.fromAbc(null));
	}
}
