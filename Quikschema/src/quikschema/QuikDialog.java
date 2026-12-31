package quikschema;

import arc.Core;
import arc.graphics.Color;
import arc.input.KeyCode;
import arc.scene.ui.layout.Table;
import arc.struct.Seq;
import arc.util.*;
import mindustry.game.Schematic;
import mindustry.gen.*;
import mindustry.ui.Styles;
import mindustry.ui.dialogs.*;
import mindustry.ui.dialogs.SchematicsDialog.SchematicImage;

import static mindustry.Vars.*;

/** The list of binds, plus the schematic picker and key recorder. */
public class QuikDialog extends BaseDialog{
    private final Binds binds;
    private final Table list = new Table();

    public QuikDialog(Binds binds){
        super("Quikschema");
        this.binds = binds;

        cont.pane(list).grow().scrollX(false).row();
        cont.button("Add", Icon.add, () -> {
            binds.all.add(new Binds.Bind());
            binds.save();
            rebuild();
        }).size(210f, 56f).padTop(8f);

        addCloseButton();
        shown(this::rebuild);
        onResize(this::rebuild);
    }

    private void rebuild(){
        list.clear();
        list.top();
        float width = Math.min(Core.graphics.getWidth() / arc.scene.ui.layout.Scl.scl() - 40f, 600f);

        if(binds.all.isEmpty()) list.add("Press Add to bind a schematic.").color(Color.lightGray).pad(20f);

        for(Binds.Bind bind : binds.all){
            Schematic s = bind.find();
            list.table(Tex.pane, row -> {
                if(s != null){
                    row.add(new SchematicImage(s).setScaling(Scaling.fit)).size(56f).padRight(6f);
                }else{
                    row.image(Icon.paste).size(56f).padRight(6f);
                }

                String text = s != null ? s.name() : bind.name.isEmpty() ? "No schematic" : "Missing: " + bind.name;
                row.add(text).color(s != null ? Color.white : Color.lightGray).growX().minWidth(0f).left().ellipsis(true);

                row.button(Icon.pencil, Styles.cleari, () -> pick(bind)).size(48f).tooltip("Choose schematic");
                row.button(Binds.label(bind.keys), () -> record(bind)).size(160f, 48f).padLeft(4f)
                    .with(b -> b.getLabel().setEllipsis(true));
                row.button(Icon.trash, Styles.cleari, () -> {
                    binds.all.remove(bind, true);
                    binds.save();
                    rebuild();
                }).size(48f).padLeft(4f).tooltip("Remove");
            }).width(width).pad(4f).row();
        }
    }

    private void pick(Binds.Bind bind){
        BaseDialog picker = new BaseDialog("@schematics");
        Table grid = new Table();
        String[] search = {""};
        Seq<String> tags = new Seq<>(), selected = new Seq<>();
        schematics.all().each(s -> s.labels.each(tags::addUnique));

        Runnable fill = () -> {
            grid.clear();
            grid.top();
            int cols = Math.max((int)(Core.graphics.getWidth() / arc.scene.ui.layout.Scl.scl(190f)), 1);
            int i = 0;
            for(Schematic s : schematics.all()){
                if(selected.any() && !s.labels.containsAll(selected)) continue;
                if(!Strings.stripColors(s.name()).toLowerCase().contains(search[0])) continue;

                grid.button(b -> {
                    b.add(new SchematicImage(s).setScaling(Scaling.fit)).size(150f).row();
                    b.add(s.name()).width(150f).ellipsis(true).get().setAlignment(Align.center);
                }, Styles.flati, () -> {
                    bind.set(s);
                    binds.save();
                    picker.hide();
                    rebuild();
                }).pad(4f);

                if(++i % cols == 0) grid.row();
            }
            if(i == 0) grid.add("@none.found").pad(20f);
        };

        picker.cont.table(t -> {
            t.image(Icon.zoom).padRight(6f);
            t.field("", value -> {
                search[0] = value.toLowerCase();
                fill.run();
            }).width(300f);
        }).row();

        if(tags.any()){
            picker.cont.pane(t -> {
                for(String tag : tags){
                    t.button(tag, Styles.togglet, () -> {
                        if(!selected.remove(tag)) selected.add(tag);
                        fill.run();
                    }).height(42f).pad(2f).with(b -> b.getLabel().setWrap(false));
                }
            }).scrollY(false).height(48f).row();
        }

        picker.cont.pane(grid).grow().scrollX(false);
        picker.addCloseButton();
        fill.run();
        picker.show();
    }

    private void record(Binds.Bind bind){
        BaseDialog recorder = new BaseDialog("Set keybind");
        Seq<KeyCode> held = new Seq<>();
        boolean[] done = {false};

        recorder.cont.add("Press a key or combo, then release.\nEscape cancels.").row();
        recorder.cont.label(() -> held.isEmpty() ? "..." : Binds.label(held)).padTop(16f);
        recorder.buttons.button("@cancel", Icon.cancel, recorder::hide).size(180f, 56f);
        recorder.buttons.button("Clear", Icon.trash, () -> {
            bind.keys.clear();
            binds.save();
            recorder.hide();
            rebuild();
        }).size(180f, 56f);

        recorder.update(() -> {
            if(done[0]) return;

            if(Core.input.keyTap(KeyCode.escape) || Core.input.keyTap(KeyCode.back)){
                done[0] = true;
                //close next frame so Escape doesn't also reach the dialog below
                Core.app.post(recorder::hide);
                return;
            }

            for(KeyCode k : KeyCode.all){
                //left/right click are needed for the buttons
                if(k == KeyCode.mouseLeft || k == KeyCode.mouseRight || k == KeyCode.scroll
                    || k == KeyCode.anyKey || k == KeyCode.unknown || k == KeyCode.unset) continue;
                if(Core.input.keyTap(k)) held.addUnique(Binds.normalize(k));
            }

            //finish as soon as any key of the combo is released
            if(held.any() && held.contains(k -> !Binds.down(k))){
                done[0] = true;
                finish(bind, held);
                Core.app.post(recorder::hide);
            }
        });
        recorder.show();
    }

    private void finish(Binds.Bind bind, Seq<KeyCode> keys){
        keys.sort(k -> k == KeyCode.controlLeft ? 0 : k == KeyCode.altLeft ? 1 : k == KeyCode.shiftLeft ? 2 : 3);

        if(keys.size == 2 && keys.contains(KeyCode.altLeft) && keys.contains(KeyCode.q)){
            ui.showInfoFade("Alt + Q is reserved for Quikschema");
            return;
        }

        //one combo can only select one schematic
        for(Binds.Bind other : binds.all){
            if(other != bind && other.keys.size == keys.size && other.keys.containsAll(keys)){
                other.keys.clear();
                ui.showInfoFade("Combo moved from " + (other.name.isEmpty() ? "another row" : other.name));
            }
        }

        bind.keys.clear();
        bind.keys.addAll(keys);
        binds.save();
        rebuild();

        String clash = Binds.conflicts(keys);
        if(!clash.isEmpty()) ui.showInfoToast("Also used by the game: " + clash, 5f);
    }
}
