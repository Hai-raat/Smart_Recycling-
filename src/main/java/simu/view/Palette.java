package simu.view;

import javafx.scene.paint.Color;
import simu.model.WasteType;

/** Colours shared by the animation and the charts, so a material always has the same colour. */
public final class Palette {
	private Palette() { }

	public static final Color PLASTIC = Color.web("#2f80ed");
	public static final Color PAPER = Color.web("#e0a030");
	public static final Color GLASS = Color.web("#2ea66a");
	public static final Color METAL = Color.web("#8a94a0");
	public static final Color REJECT = Color.web("#d64545");
	public static final Color TEAL = Color.web("#3f86a8");
	public static final Color SORTING = Color.web("#6b7785");
	public static final Color INK = Color.web("#1f2d3a");
	public static final Color MUTED = Color.web("#6b7785");
	public static final Color ROAD = Color.web("#4b5864");
	public static final Color ROAD_LINE = Color.web("#a9b6c2");
	public static final Color BACKGROUND = Color.web("#eaf0f5");
	public static final Color CARD = Color.WHITE;
	public static final Color CARD_BORDER = Color.web("#c9d4de");
	public static final Color OK = Color.web("#2e8b57");
	public static final Color WARN = Color.web("#e07b00");
	public static final Color BAD = Color.web("#d64545");

	public static Color of(WasteType t) {
		switch (t) {
		case PLASTIC: return PLASTIC;
		case PAPER: return PAPER;
		case GLASS: return GLASS;
		case METAL: return METAL;
		default: return REJECT;
		}
	}

	/** Colour of a material by its ordinal number (0 = plastic ... 4 = contaminated). */
	public static Color of(int typeOrdinal) { return of(WasteType.values()[typeOrdinal]); }

	/** Web colour string such as #2f80ed, for CSS styles. */
	public static String css(Color c) {
		return String.format("#%02x%02x%02x", (int) Math.round(c.getRed() * 255),
				(int) Math.round(c.getGreen() * 255), (int) Math.round(c.getBlue() * 255));
	}
}
