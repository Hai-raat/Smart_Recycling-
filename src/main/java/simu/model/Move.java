package simu.model;

/** One batch travelling from one place of the facility to another (reported to the animation). */
public record Move(int batchId, WasteType type, double quantity, FacilityNode from, FacilityNode to) { }
