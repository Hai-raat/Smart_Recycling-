package simu.view;

import org.junit.jupiter.api.Test;
import simu.model.StationState;

import static org.junit.jupiter.api.Assertions.*;

class PaletteTest {
	@Test
	void stateColours() {
		assertEquals(Palette.OK, Palette.of(StationState.PROCESSING));
		assertEquals(Palette.WARN, Palette.of(StationState.BLOCKED));
		assertEquals(Palette.BAD, Palette.of(StationState.DOWN));
		assertEquals(Palette.IDLE, Palette.of(StationState.IDLE));
	}

	@Test
	void cssOfBrand() {
		assertEquals("#1e7a4c", Palette.css(Palette.BRAND));
	}
}
