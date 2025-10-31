package xyz.wvr.vmrust.iloverust;

import org.graalvm.polyglot.Context;
import org.graalvm.polyglot.Value;

public class LoadedRustLibrary implements AutoCloseable {
    private final Context context;
    private final Value library;

    public LoadedRustLibrary(Context context, Value library) {
        this.context = context;
        this.library = library;
    }

    public Value getFunction(String name) {
        Value member = library.getMember(name);
        if (member != null && member.canExecute()) {
            return member;
        }
        return null;
    }

    @Override
    public void close() {
        context.close();
    }
}