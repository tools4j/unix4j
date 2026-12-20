package org.unix4j.unix;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.IOException;
import java.util.List;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.unix4j.Unix4j;
import org.unix4j.context.DefaultExecutionContext;
import org.unix4j.context.ExecutionContextFactory;

/**
 * Listing the current directory implicitly or with an explicit "." must give the same result.
 */
public class LsCurrentDirectoryTest {

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	private List<String> ls(final File dir, final String... paths) {
		final ExecutionContextFactory factory = new ExecutionContextFactory() {
			@Override
			public org.unix4j.context.ExecutionContext createExecutionContext() {
				final DefaultExecutionContext context = new DefaultExecutionContext();
				context.setCurrentDirectory(dir);
				return context;
			}
		};
		final Unix4jCommandBuilder builder = Unix4j.use(factory);
		return (paths.length == 0 ? builder.ls() : builder.ls(paths)).toStringList();
	}

	private List<String> lsAll(final File dir, final String... paths) {
		final ExecutionContextFactory factory = new ExecutionContextFactory() {
			@Override
			public org.unix4j.context.ExecutionContext createExecutionContext() {
				final DefaultExecutionContext context = new DefaultExecutionContext();
				context.setCurrentDirectory(dir);
				return context;
			}
		};
		final Unix4jCommandBuilder builder = Unix4j.use(factory);
		return (paths.length == 0 ? builder.ls(Ls.Options.a) : builder.ls(Ls.Options.a, paths)).toStringList();
	}

	private File setup() throws IOException {
		final File base = folder.newFolder("base");
		new File(base, "a.txt").createNewFile();
		new File(base, "sub").mkdir();
		return base;
	}

	@Test
	public void explicitDotIsListedEvenThoughItIsHidden() throws IOException {
		final File base = setup();
		final List<String> lines = ls(base, ".");
		assertTrue(lines.toString(), lines.contains("a.txt"));
		assertTrue(lines.toString(), lines.contains("sub"));
	}

	@Test
	public void noPathIsTheSameAsDot() throws IOException {
		final File base = setup();
		assertEquals(ls(base, "."), ls(base));
		assertEquals(lsAll(base, "."), lsAll(base));
	}

	@Test
	public void parentEntryStaysWithinCurrentDirectory() throws IOException {
		final File base = setup();
		final List<String> lines = lsAll(base);
		assertTrue(lines.toString(), lines.contains("."));
		assertTrue(lines.toString(), lines.contains(".."));
		assertTrue(lines.toString(), lines.contains("a.txt"));
	}
}
