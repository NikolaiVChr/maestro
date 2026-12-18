package com.digero.maestro.view;

import static org.junit.jupiter.api.Assertions.assertEquals;

import javax.sound.midi.MidiMessage;
import javax.sound.midi.Receiver;
import javax.swing.SwingUtilities;

import com.digero.common.midi.SequencerWrapper;
import com.digero.maestro.midi.TrackInfo;
import org.junit.jupiter.api.Test;

class NoteGraphTest {

    @Test
    void shouldPreserveCustomNoteDimensions() throws Exception {
        SequencerWrapper sequencer = new SequencerWrapper() {
            @Override
            public Receiver createReceiver() {
                return new Receiver() {
                    @Override
                    public void send(MidiMessage message, long timeStamp) {
                    }

                    @Override
                    public void close() {
                    }
                };
            }
        };

        try {
            SwingUtilities.invokeAndWait(() -> {
                NoteGraph graph = new NoteGraph(
                        sequencer, (TrackInfo) null, -1, 1, 3, 5) {
                };

                try {
                    assertEquals(3.0, graph.NOTE_WIDTH_PX);
                    assertEquals(5.0, graph.NOTE_HEIGHT_PX);
                } finally {
                    graph.discard();
                }
            });
        } finally {
            sequencer.discard();
        }
    }
}