package org.unix4j.unix;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;

import junit.framework.Assert;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.unix4j.Unix4j;
import org.unix4j.context.DefaultExecutionContext;
import org.unix4j.context.ExecutionContext;
import org.unix4j.context.ExecutionContextFactory;

public class MvTest {

	private File dir;

	private final ExecutionContextFactory config = new ExecutionContextFactory() {
		@Override
		public ExecutionContext createExecutionContext() {
			final DefaultExecutionContext context = new DefaultExecutionContext();
			context.setCurrentDirectory(dir);
			return context;
		}
	};

	@Before
	public void setUp() throws IOException {
		dir = Files.createTempDirectory("mvtest").toFile();
	}

	@After
	public void tearDown() {
		delete(dir);
	}

	private static void delete(File file) {
		final File[] children = file.listFiles();
		if (children != null) {
			for (final File child : children) {
				delete(child);
			}
		}
		file.delete();
	}

	private File create(String name, String content) throws IOException {
		final File file = new File(dir, name);
		Files.write(file.toPath(), content.getBytes("UTF-8"));
		return file;
	}

	private String read(String name) throws IOException {
		return new String(Files.readAllBytes(new File(dir, name).toPath()), "UTF-8");
	}

	@Test
	public void rename() throws IOException {
		create("a.txt", "a");
		Unix4j.use(config).mv("a.txt", "b.txt").toStringResult();
		Assert.assertFalse(new File(dir, "a.txt").exists());
		Assert.assertEquals("a", read("b.txt"));
	}

	@Test
	public void overwritesExistingTarget() throws IOException {
		create("a.txt", "a");
		create("b.txt", "b");
		Unix4j.use(config).mv("a.txt", "b.txt").toStringResult();
		Assert.assertEquals("a", read("b.txt"));
	}

	@Test
	public void noClobberKeepsExistingTarget() throws IOException {
		create("a.txt", "a");
		create("b.txt", "b");
		Unix4j.use(config).mv(Mv.Options.noClobber, "a.txt", "b.txt").toStringResult();
		Assert.assertEquals("a", read("a.txt"));
		Assert.assertEquals("b", read("b.txt"));
	}

	@Test
	public void multipleSourcesIntoDirectoryWithWildcard() throws IOException {
		create("a.txt", "a");
		create("b.txt", "b");
		new File(dir, "sub").mkdir();
		Unix4j.use(config).mv("*.txt", "sub").toStringResult();
		Assert.assertEquals("a", read("sub/a.txt"));
		Assert.assertEquals("b", read("sub/b.txt"));
		Assert.assertFalse(new File(dir, "a.txt").exists());
	}

	@Test
	public void verbose() throws IOException {
		create("a.txt", "a");
		final String out = Unix4j.use(config).mv(Mv.Options.verbose, "a.txt", "b.txt").toStringResult();
		Assert.assertEquals("renamed 'a.txt' -> 'b.txt'", out);
	}

	@Test
	public void backupUsesDefaultSuffix() throws IOException {
		create("a.txt", "a");
		create("b.txt", "b");
		final String out = Unix4j.use(config).mv("-bv", "a.txt", "b.txt").toStringResult();
		Assert.assertEquals("a", read("b.txt"));
		Assert.assertEquals("b", read("b.txt~"));
		Assert.assertEquals("renamed 'a.txt' -> 'b.txt' (backup: 'b.txt~')", out);
	}

	@Test
	public void backupWithCustomSuffix() throws IOException {
		create("a.txt", "a");
		create("b.txt", "b");
		Unix4j.use(config).mv("-b", "--suffix", ".bak", "--paths", "a.txt", "b.txt").toStringResult();
		Assert.assertEquals("b", read("b.txt.bak"));
	}

	@Test(expected = IllegalArgumentException.class)
	public void backupAndNoClobberAreExclusive() throws IOException {
		create("a.txt", "a");
		Unix4j.use(config).mv("-bn", "a.txt", "b.txt").toStringResult();
	}

	@Test
	public void updateSkipsWhenDestinationIsNewer() throws IOException {
		final File a = create("a.txt", "a");
		final File b = create("b.txt", "b");
		a.setLastModified(1000000L);
		b.setLastModified(2000000L);
		Unix4j.use(config).mv(Mv.Options.update, "a.txt", "b.txt").toStringResult();
		Assert.assertEquals("a", read("a.txt"));
		Assert.assertEquals("b", read("b.txt"));
		a.setLastModified(3000000L);
		Unix4j.use(config).mv(Mv.Options.update, "a.txt", "b.txt").toStringResult();
		Assert.assertEquals("a", read("b.txt"));
	}

	@Test
	public void noTargetDirectoryRejectsMoveIntoDirectory() throws IOException {
		create("a.txt", "a");
		new File(dir, "sub").mkdir();
		try {
			Unix4j.use(config).mv(Mv.Options.noTargetDirectory, "a.txt", "sub").toStringResult();
			Assert.fail("expected exception");
		} catch (RuntimeException e) {
			Assert.assertTrue(new File(dir, "a.txt").exists());
		}
	}

	@Test
	public void targetDirectory() throws IOException {
		create("a.txt", "a");
		create("b.txt", "b");
		new File(dir, "sub").mkdir();
		Unix4j.use(config).mv("--targetDirectory", "sub", "--paths", "a.txt", "b.txt").toStringResult();
		Assert.assertEquals("a", read("sub/a.txt"));
		Assert.assertEquals("b", read("sub/b.txt"));
	}

	@Test(expected = RuntimeException.class)
	public void sameFileFails() throws IOException {
		create("a.txt", "a");
		Unix4j.use(config).mv("a.txt", "./a.txt").toStringResult();
	}

	@Test
	public void args() throws IOException {
		create("a.txt", "a");
		Unix4j.use(config).mv("-n", "a.txt", "b.txt").toStringResult();
		Assert.assertEquals("a", read("b.txt"));
	}

	@Test(expected = IllegalArgumentException.class)
	public void multipleSourcesRequireDirectoryTarget() throws IOException {
		create("a.txt", "a");
		create("b.txt", "b");
		Unix4j.use(config).mv("a.txt", "b.txt", "c.txt").toStringResult();
	}
}
