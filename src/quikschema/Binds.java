package quikschema;

import arc.Core;
import arc.input.*;
import arc.struct.Seq;
import arc.util.Log;
import arc.util.serialization.Jval;
import mindustry.game.Schematic;

import static mindustry.Vars.schematics;

/** Saved bindings and key combo helpers. */
public class Binds{
    static final String setting = "quikschema-binds";

    public static class Bind{
        public String file = "", name = "";
        public final Seq<KeyCode> keys = new Seq<>();

        /** @return the bound schematic, or null if none is picked or it was deleted. */
        public Schematic find(){
            if(name.isEmpty() && file.isEmpty()) return null;
            Schematic s = schematics.all().find(o -> fileOf(o).equals(file) && o.name().equals(name));
            if(s == null && !file.isEmpty()) s = schematics.all().find(o -> fileOf(o).equals(file));
            if(s == null) s = schematics.all().find(o -> o.name().equals(name));
            return s;
        }

        public void set(Schematic s){
            file = fileOf(s);
            name = s.name();
        }
    }

    public final Seq<Bind> all = new Seq<>();

    static String fileOf(Schematic s){
        return s.file == null ? "" : s.file.name();
    }

    public void load(){
        all.clear();
        try{
            for(Jval v : Jval.read(Core.settings.getString(setting, "[]")).asArray()){
                Bind b = new Bind();
                b.file = v.getString("file", "");
                b.name = v.getString("name", "");
                for(String key : v.getString("keys", "").split(",")){
                    KeyCode code = Seq.with(KeyCode.all).find(k -> k.name().equals(key));
                    if(code != null) b.keys.add(code);
                }
                all.add(b);
            }
        }catch(Exception e){
            Log.err("Quikschema: could not read saved binds", e);
        }
    }

    public void save(){
        Jval array = Jval.newArray();
        for(Bind b : all){
            Jval v = Jval.newObject();
            v.put("file", b.file);
            v.put("name", b.name);
            v.put("keys", b.keys.toString(",", KeyCode::name));
            array.add(v);
        }
        Core.settings.put(setting, array.toString(Jval.Jformat.plain));
    }

    /** Left and right modifiers count as the same key. */
    static KeyCode normalize(KeyCode k){
        if(k == KeyCode.altRight) return KeyCode.altLeft;
        if(k == KeyCode.shiftRight) return KeyCode.shiftLeft;
        if(k == KeyCode.controlRight) return KeyCode.controlLeft;
        return k;
    }

    static boolean down(KeyCode k){
        if(k == KeyCode.altLeft) return Core.input.keyDown(k) || Core.input.keyDown(KeyCode.altRight);
        if(k == KeyCode.shiftLeft) return Core.input.keyDown(k) || Core.input.keyDown(KeyCode.shiftRight);
        if(k == KeyCode.controlLeft) return Core.input.keyDown(k) || Core.input.keyDown(KeyCode.controlRight);
        return Core.input.keyDown(k);
    }

    static boolean tapped(KeyCode k){
        if(k == KeyCode.altLeft) return Core.input.keyTap(k) || Core.input.keyTap(KeyCode.altRight);
        if(k == KeyCode.shiftLeft) return Core.input.keyTap(k) || Core.input.keyTap(KeyCode.shiftRight);
        if(k == KeyCode.controlLeft) return Core.input.keyTap(k) || Core.input.keyTap(KeyCode.controlRight);
        return Core.input.keyTap(k);
    }

    /** True on the frame the combo is completed, with no extra Ctrl/Alt/Shift held. */
    static boolean pressed(Seq<KeyCode> keys){
        if(keys.isEmpty()) return false;
        for(KeyCode mod : new KeyCode[]{KeyCode.altLeft, KeyCode.shiftLeft, KeyCode.controlLeft}){
            if(down(mod) && !keys.contains(mod)) return false;
        }
        return !keys.contains(k -> !down(k)) && keys.contains(Binds::tapped);
    }

    static String label(Seq<KeyCode> keys){
        if(keys.isEmpty()) return "Set key";
        return keys.toString(" + ", k -> {
            if(k == KeyCode.altLeft) return "Alt";
            if(k == KeyCode.shiftLeft) return "Shift";
            if(k == KeyCode.controlLeft) return "Ctrl";
            return k.value;
        });
    }

    /** Names of game keybinds that share a non-modifier key with this combo. */
    static String conflicts(Seq<KeyCode> keys){
        Seq<String> out = new Seq<>();
        for(KeyBind bind : KeyBind.all){
            KeyBind.Axis a = bind.value;
            for(KeyCode k : new KeyCode[]{a.key, a.min, a.max}){
                if(k == null || k == KeyCode.unset) continue;
                KeyCode n = normalize(k);
                if(n == KeyCode.altLeft || n == KeyCode.shiftLeft || n == KeyCode.controlLeft) continue;
                if(keys.contains(n)) out.addUnique(Core.bundle.get("keybind." + bind.name + ".name", bind.name));
            }
        }
        if(out.size > 4) out.truncate(4);
        return out.toString(", ");
    }
}
