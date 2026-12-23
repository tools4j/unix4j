package org.unix4j.unix.mv;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import org.unix4j.command.AbstractCommand;
import org.unix4j.context.ExecutionContext;
import org.unix4j.line.Line;
import org.unix4j.line.SimpleLine;
import org.unix4j.processor.LineProcessor;
import org.unix4j.unix.Mv;
import org.unix4j.util.FileUtil;

/**
 * Implementation of the {@link Mv mv} command.
 */
class MvCommand extends AbstractCommand<MvArguments> {
	public MvCommand(MvArguments arguments) {
		super(Mv.NAME, arguments);
	}

	@Override
	public LineProcessor execute(ExecutionContext context, final LineProcessor output) {
		final MvArguments args = getArguments(context);
		final File currentDir = context.getCurrentDirectory();

		final boolean fromFiles = args.isFilesSet();
		final List<File> operands = new ArrayList<File>();
		if (fromFiles) {
			operands.addAll(Arrays.asList(args.getFiles()));
		} else if (args.isPathsSet()) {
			final String[] paths = args.getPaths();
			final boolean lastIsDest = !args.isTargetDirectorySet();
			for (int i = 0; i < paths.length; i++) {
				if (lastIsDest && i == paths.length - 1) {
					operands.add(FileUtil.toAbsoluteFile(currentDir, new File(paths[i])));
				} else {
					final List<File> expanded = FileUtil.expandFiles(currentDir, paths[i]);
					if (expanded.isEmpty()) {
						throw new IllegalArgumentException("no file found for path argument: " + paths[i]);
					}
					operands.addAll(expanded);
				}
			}
		}

		if (args.isBackup() && args.isNoClobber()) {
			throw new IllegalArgumentException("options --backup and --noClobber are mutually exclusive");
		}
		if (args.isNoTargetDirectory() && args.isTargetDirectorySet()) {
			throw new IllegalArgumentException("options --noTargetDirectory and --targetDirectory are mutually exclusive");
		}

		final List<File> sources;
		final File target;
		if (args.isTargetDirectorySet()) {
			target = FileUtil.toAbsoluteFile(currentDir, new File(args.getTargetDirectory()));
			sources = operands;
			if (sources.isEmpty()) {
				throw new IllegalArgumentException("missing file operand");
			}
			if (!target.isDirectory()) {
				throw new IllegalArgumentException("target is not a directory: " + target.getAbsolutePath());
			}
		} else {
			if (operands.size() < 2) {
				throw new IllegalArgumentException("mv requires at least a source and a target operand");
			}
			sources = operands.subList(0, operands.size() - 1);
			target = operands.get(operands.size() - 1);
			if (args.isNoTargetDirectory() && sources.size() > 1) {
				throw new IllegalArgumentException("extra operand with --noTargetDirectory: " + sources.get(1));
			}
			if (sources.size() > 1 && !target.isDirectory()) {
				throw new IllegalArgumentException("target is not a directory: " + target.getAbsolutePath());
			}
		}
		final boolean moveIntoDirectory = !args.isNoTargetDirectory() && target.isDirectory();
		final String suffix = getBackupSuffix(args);

		return new LineProcessor() {
			@Override
			public boolean processLine(Line line) {
				return false;// we want no input lines
			}

			@Override
			public void finish() {
				for (final File source : sources) {
					final File dest = moveIntoDirectory ? new File(target, source.getName()) : target;
					final String message = move(source, dest, args, suffix, currentDir);
					if (message != null && args.isVerbose()) {
						output.processLine(new SimpleLine(message));
					}
				}
				output.finish();
			}
		};
	}

	private static String getBackupSuffix(MvArguments args) {
		if (args.isSuffixSet()) {
			return args.getSuffix();
		}
		final String env = System.getenv("SIMPLE_BACKUP_SUFFIX");
		return env != null && !env.isEmpty() ? env : "~";
	}

	/**
	 * Moves the source to dest and returns the verbose message, or null if the
	 * file was skipped.
	 */
	private static String move(File source, File dest, MvArguments args, String suffix, File currentDir) {
		if (!Files.exists(source.toPath(), LinkOption.NOFOLLOW_LINKS)) {
			throw new IllegalArgumentException("cannot stat '" + display(source, currentDir) + "': No such file or directory");
		}
		final boolean destExists = Files.exists(dest.toPath(), LinkOption.NOFOLLOW_LINKS);
		if (destExists) {
			try {
				if (Files.isSameFile(source.toPath(), dest.toPath())) {
					throw new IllegalArgumentException("'" + display(source, currentDir) + "' and '" + display(dest, currentDir) + "' are the same file");
				}
			} catch (IOException e) {
				// cannot compare, let the move decide
			}
			if (args.isNoClobber()) {
				return null;
			}
			if (args.isUpdate() && dest.lastModified() >= source.lastModified()) {
				return null;
			}
			if (dest.isDirectory() && !source.isDirectory()) {
				throw new IllegalArgumentException("cannot overwrite directory '" + display(dest, currentDir) + "' with non-directory");
			}
		}
		File backup = null;
		try {
			if (destExists && args.isBackup()) {
				backup = new File(dest.getPath() + suffix);
				Files.move(dest.toPath(), backup.toPath(), StandardCopyOption.REPLACE_EXISTING);
			}
			Files.move(source.toPath(), dest.toPath(), StandardCopyOption.REPLACE_EXISTING);
		} catch (IOException e) {
			throw new IllegalStateException("cannot move '" + display(source, currentDir) + "' to '" + display(dest, currentDir) + "': " + e, e);
		}
		final StringBuilder sb = new StringBuilder();
		sb.append("renamed '").append(display(source, currentDir)).append("' -> '").append(display(dest, currentDir)).append("'");
		if (backup != null) {
			sb.append(" (backup: '").append(display(backup, currentDir)).append("')");
		}
		return sb.toString();
	}

	private static String display(File file, File currentDir) {
		final Path path = file.toPath().toAbsolutePath().normalize();
		final Path base = currentDir.toPath().toAbsolutePath().normalize();
		return path.startsWith(base) && !path.equals(base) ? base.relativize(path).toString() : path.toString();
	}
}
