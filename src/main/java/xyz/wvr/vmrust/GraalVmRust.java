package xyz.wvr.vmrust;

import org.graalvm.polyglot.Context;
import org.graalvm.polyglot.Source;
import xyz.wvr.vmrust.iloverust.*;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.concurrent.TimeUnit;

public final class GraalVmRust {
    static {
        checkRustcExists();
    }

    public static LoadedRustLibrary loadFromFile(Path rustSourceFile) {
        Path bitcodeFile = RustCompiler.compile(rustSourceFile);
        return loadBitcode(bitcodeFile);
    }

    public static LoadedRustLibrary loadFromCode(String rustCode) {
        Path tempFile = null;
        try {
            tempFile = Files.createTempFile("graalvm-rust-", ".rs");
            Files.writeString(tempFile, rustCode);
            Path bitcodeFile = RustCompiler.compile(tempFile);
            return loadBitcode(bitcodeFile);
        } catch (IOException e) {
            throw new RustExecutionException("Failed to create temporary file for Rust code", e);
        } finally {
            if (tempFile != null) {
                try {
                    Files.deleteIfExists(tempFile);
                } catch (IOException ignored) {
                }
            }
        }
    }

    private static LoadedRustLibrary loadBitcode(Path bitcodeFile) {
        Context context = Context.newBuilder("llvm")
                .allowAllAccess(true)
                .option("llvm.libraryPath", getRustSysrootLibPath())
                .option("llvm.verifyBitcode", "false")
//                .option("llvm.managed", "true")
                .build();
        try {
            Source source = Source.newBuilder("llvm", bitcodeFile.toFile()).build();
            return new LoadedRustLibrary(context, context.eval(source));
        } catch (Exception e) {
            context.close();
            throw new RustExecutionException("Failed to load LLVM bitcode: " + e.getMessage(), e);
        }
    }

    private static void checkRustcExists() {
        try {
            Process process = new ProcessBuilder("rustc", "--version").start();
            boolean finished = process.waitFor(5, TimeUnit.SECONDS);
            if (!finished || process.exitValue() != 0) {
                throw new IOException("'rustc --version' process finished with an error.");
            }
        } catch (IOException | InterruptedException e) {
            throw new RustExecutionException(
                    "Rust compiler 'rustc' not found in system PATH.\n" +
                            "Please install Rust by following the instructions at https://www.rust-lang.org/tools/install", e
            );
        }
    }

    private static String getRustSysrootLibPath() {
        try {
            Process process = new ProcessBuilder("rustc", "--print", "sysroot").start();
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(process.getInputStream()))) {
                String sysroot = reader.readLine();
                return Paths.get(sysroot.trim(), "lib").toAbsolutePath().toString();
            }
        } catch (IOException e) {
            throw new RustExecutionException("Failed to determine Rust sysroot path.", e);
        }
    }

    private static class RustCompiler {
        static Path compile(Path sourceFile) {
            try {
                Path outputDir = Files.createTempDirectory("graalvm-rust-build-");
                Path outputFile = outputDir.resolve(sourceFile.getFileName().toString().replace(".rs", ".bc"));

                ProcessBuilder pb = new ProcessBuilder(
                        "rustc",
                        "--crate-type=cdylib",
                        "--emit=llvm-bc",
                        sourceFile.toAbsolutePath().toString(),
                        "-o",
                        outputFile.toAbsolutePath().toString()
                );

                Process process = pb.start();

                String output = new String(process.getInputStream().readAllBytes());
                String errorOutput = new String(process.getErrorStream().readAllBytes());

                boolean finished = process.waitFor(30, TimeUnit.SECONDS);
                if (!finished || process.exitValue() != 0) {
                    throw new RustExecutionException(
                            "Rust compilation failed. Exit code: " + process.exitValue() + "\n" +
                                    "Command: " + String.join(" ", pb.command()) + "\n" +
                                    "Compiler output:\n" + output + "\n" + errorOutput
                    );
                }
                return outputFile;

            } catch (IOException | InterruptedException e) {
                throw new RustExecutionException("Error while invoking the Rust compiler", e);
            }
        }
    }
}