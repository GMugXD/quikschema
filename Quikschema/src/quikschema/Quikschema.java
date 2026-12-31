package quikschema;

import arc.*;
import arc.input.KeyCode;
import arc.struct.Seq;
import mindustry.game.EventType.*;
import mindustry.game.Schematic;
import mindustry.gen.Icon;
import mindustry.mod.Mod;
import mindustry.ui.Styles;

import static mindustry.Vars.*;

public class Quikschema extends Mod{
    private final Binds binds = new Binds();
    private final Seq<KeyCode> openKeys = Seq.with(KeyCode.altLeft, KeyCode.q);
    private QuikDialog dialog;

    public Quikschema(){
        Events.on(ClientLoadEvent.class, e -> {
            binds.load();
            dialog = new QuikDialog(binds);

            ui.hudGroup.fill(t -> {
                t.name = "quikschema";
                t.left();
                t.button(Icon.paste, Styles.cleari, () -> dialog.show()).size(48f).tooltip("Quikschema (Alt + Q)");
                t.visible(() -> ui.hudfrag.shown && state.isGame());
            });

            Events.run(Trigger.update, this::update);
        });
    }

    private boolean busy(){
        return Core.scene.hasDialog() || Core.scene.hasField() || ui.chatfrag.shown() || ui.consolefrag.shown();
    }

    private void update(){
        if(busy()) return;

        if(Binds.pressed(openKeys)){
            //open next frame, after the game has handled this frame's input
            Core.app.post(() -> dialog.show());
            return;
        }

        if(!state.isGame() || player.dead()) return;

        //the longest matching combo wins, so Alt + W beats W
        Binds.Bind best = null;
        for(Binds.Bind b : binds.all){
            if(Binds.pressed(b.keys) && (best == null || b.keys.size > best.keys.size)) best = b;
        }
        if(best == null) return;

        Binds.Bind chosen = best;
        //apply next frame, so game actions on the same keys (flip, rotate...) don't alter it
        Core.app.post(() -> select(chosen));
    }

    private void select(Binds.Bind bind){
        if(!state.isGame() || player.dead() || busy()) return;

        Schematic s = bind.find();
        if(s == null){
            ui.showInfoFade("Quikschema: schematic '" + bind.name + "' not found");
        }else if(!state.rules.schematicsAllowed){
            ui.showInfoFade("@schematic.disabled");
        }else{
            control.input.useSchematic(s);
        }
    }
}
