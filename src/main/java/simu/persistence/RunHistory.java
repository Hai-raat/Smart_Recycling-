package simu.persistence;

import java.io.IOException;
import java.util.List;

/** Storage of finished runs so that different scenarios can be compared later. */
public interface RunHistory {
	void append(RunRecord record) throws IOException;
	List<RunRecord> loadAll() throws IOException;
	void clear() throws IOException;
}
