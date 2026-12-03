package simu.model;

/** Material category of a waste batch. The first four have their own processing line. */
public enum WasteType {
	PLASTIC("Plastic", 'P'), PAPER("Paper", 'A'), GLASS("Glass", 'G'),
	METAL("Metal", 'M'), CONTAMINATED("Contaminated", 'X');

	private final String label;
	private final char symbol;

	WasteType(String label, char symbol) { this.label = label; this.symbol = symbol; }

	public String getLabel() { return label; }
	/** One-letter symbol used on the animated batch markers. */
	public char getSymbol() { return symbol; }
	/** True for the materials that have a processing line and a storage area. */
	public boolean isRecyclable() { return this != CONTAMINATED; }
}
