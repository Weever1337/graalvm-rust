import org.graalvm.polyglot.Value;
import xyz.wvr.vmrust.GraalVmRust;
import xyz.wvr.vmrust.iloverust.*;

public class GraalRustTest {
    public static void main(String[] args) {
        String rustCode =
                "#[no_mangle]\n" +
                        "pub extern \"C\" fn add_integers(a: i32, b: i32) -> i32 {\n" +
                        "    a + b\n" +
                        "}\n";

        try {
            try (LoadedRustLibrary rustLibrary = GraalVmRust.loadFromCode(rustCode)) {
                Value addFunction = rustLibrary.getFunction("add_integers");

                if (addFunction != null) {
                    Value result = addFunction.execute(20, 22);
                    System.out.println("result from Rust: " + result.asInt());
                } else {
                    System.err.println("error: function 'add_integers' is not defined.");
                }
            }
        } catch (RustExecutionException e) {
            System.err.println("\nrust error:");
            System.err.println(e.getMessage());
            if (e.getCause() != null) {
                System.err.println("reason: " + e.getCause().getMessage());
            }
        }
    }
}