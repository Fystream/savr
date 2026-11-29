package habyt.app;

import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;

/** Lets the web app tell the home-screen widget to redraw after data changes. */
@CapacitorPlugin(name = "HabytWidget")
public class WidgetPlugin extends Plugin {
    @PluginMethod
    public void refresh(PluginCall call) {
        HabytWidget.updateAll(getContext());
        call.resolve();
    }
}
