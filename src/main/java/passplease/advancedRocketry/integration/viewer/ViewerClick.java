package passplease.advancedRocketry.integration.viewer;

import java.util.function.Consumer;
import passplease.advancedRocketry.GUI.LatheMenu;

/** Installed only by active viewer plugins. EMI owns the UI when both are present. */
public final class ViewerClick {
    static volatile Consumer<Process> jei;
    static volatile Consumer<Process> emi;

    public static boolean open(LatheMenu menu) {
        var handler = emi != null ? emi : jei;
        if (handler == null) return false;
        for (var process : Process.values()) if (process.accepts(menu)) {
            handler.accept(process);
            return true;
        }
        return false;
    }
}
