package com.digero.common.midi;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;

import java.io.File;
import java.lang.reflect.Field;

import org.junit.jupiter.api.Test;

class SynthesizerFactoryTest {
    @Test
    void shouldHandleNullSoundFontLocation() throws ReflectiveOperationException {
        Field field = SynthesizerFactory.class.getDeclaredField("soundFontFile");
        field.setAccessible(true);

        File original = (File) field.get(null);

        try {
            SynthesizerFactory.setSoundbank(null);

            assertDoesNotThrow(() -> {
                SynthesizerFactory.userOwnSoundFontExist();
            });
        } finally {
            SynthesizerFactory.setSoundbank(original);
        }
    }
}