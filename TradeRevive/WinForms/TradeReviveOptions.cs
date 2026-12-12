using System;
using System.Collections.Generic;
using System.Windows.Forms;
using System.Reflection;
using System.Linq;

internal static class TradeReviveOptions
{
    internal const string ModeKey = "cfg_trade_gem_revive";
    internal const string VillageKey = "cfg_trade_village";
    static readonly string[] Seconds = { "1", "5", "10" };
    static readonly string[] Extra = { "Về làng", "1 giây · Ngọc", "5 giây · Ngọc", "10 giây · Ngọc" };

    const BindingFlags F = BindingFlags.Instance | BindingFlags.Public | BindingFlags.NonPublic;

    // The native form rebuilds its settings on Apply, then raises Event_0.
    // Register before the row handler, which consumes string_0 synchronously.
    internal static ComboBox BindTradeForm(Form form)
    {
        var t = form.GetType();
        if (t.FullName != "a.d" || Convert.ToInt32(t.GetField("settingsFeature", F).GetValue(form)) != 9
            || t.GetField("eventHandler4", F).GetValue(form) != null)
            throw new InvalidOperationException("Expected a new trade form before row handlers");
        var panel = t.GetField("modernTrade", F).GetValue(form);
        var box = (ComboBox)panel.GetType().GetProperty("CboHoiSinhBuon", F).GetValue(panel);
        var loaded = (IDictionary<string,string>)t.GetField("loadedOptions", F).GetValue(form);
        var result = t.GetField("string_0", F);
        Attach(box);
        Restore(box, loaded);
        // Closing a native form can dispose its controls before Event_0 runs.
        var choice = new Dictionary<string,string>();
        Save(box, choice);
        box.SelectedIndexChanged += (sender, args) => {
            if (!box.Disposing && !box.IsDisposed)
            {
                choice.Clear();
                if (box.SelectedIndex < 0)
                {
                    choice[ModeKey] = "LEGACY";
                    choice[VillageKey] = "0";
                }
                else Save(box, choice);
            }
        };
        EventHandler apply = (sender, args) => {
            string serialized = (string)result.GetValue(form);
            if (string.IsNullOrEmpty(serialized)) return;
            // Retain all native options and their order. Never carry a previous
            // opt-in through a native delay that disagrees with this selection.
            var parts = serialized.Split(';');
            string mode = choice[ModeKey];
            if (mode != "LEGACY" && (!MatchesOnce(parts, "db_hs", choice["db_hs"])
                || !MatchesOnce(parts, "db_hs_sec", choice["db_hs_sec"]))) mode = "LEGACY";
            var kept = parts.Where(v => !v.StartsWith(ModeKey + "=", StringComparison.Ordinal)
                && !v.StartsWith(VillageKey + "=", StringComparison.Ordinal));
            result.SetValue(form, string.Join(";", kept) + ";" + ModeKey + "=" + mode
                + ";" + VillageKey + "=" + choice[VillageKey]);
        };
        t.GetMethod("add_Event_0", F).Invoke(form, new object[]{apply});
        return box;
    }

    static bool MatchesOnce(string[] parts, string key, string value)
    {
        string prefix = key + "=";
        return parts.Count(part => part.StartsWith(prefix, StringComparison.Ordinal)) == 1
            && parts.Contains(prefix + value);
    }

    // Called once after the native trade panel has been created.
    internal static void Attach(ComboBox box)
    {
        if (box == null || box.Sorted || box.Items.Count != 3)
            throw new InvalidOperationException("Unexpected V7.20 trade control");
        for (int i = 0; i < 3; ++i)
            if (!Equals(box.Items[i], Seconds[i] + " giây"))
                throw new InvalidOperationException("Unexpected V7.20 item order");
        box.Items.AddRange(Extra);
    }

    // Run on the dictionary returned by B.c.A() before the enclosing form merges it.
    internal static void Save(ComboBox box, IDictionary<string,string> options)
    {
        int index = box.SelectedIndex;
        if (index < 0) throw new InvalidOperationException("No trade revive selection");
        // A scoped update must explicitly clear previous consent, even on legacy choices.
        options[ModeKey] = "LEGACY";
        options[VillageKey] = index == 3 ? "1" : "0";
        if (index < 4 || index > 6) return; // keep custom legacy delays
        int slot = index - 4;
        if (!Equals(box.Items[index], Extra[index - 3]))
            throw new InvalidOperationException("Unexpected gem option");
        options["db_hs"] = slot.ToString(System.Globalization.CultureInfo.InvariantCulture);
        options["db_hs_sec"] = Seconds[slot];
        options[ModeKey] = "GEM_" + Seconds[slot];
    }

    // Restore only after the original loader has applied the legacy delay.
    internal static void Restore(ComboBox box, IDictionary<string,string> options)
    {
        string mode, delay, village;
        if (!options.TryGetValue(ModeKey, out mode)) return;
        if (!options.TryGetValue(VillageKey, out village)) return;
        if (mode == "LEGACY" && village == "1") box.SelectedIndex = 3;
        if (village != "0" || !options.TryGetValue("db_hs_sec", out delay)) return;
        string index;
        if (!options.TryGetValue("db_hs", out index)) return;
        int slot = Array.IndexOf(Seconds, delay);
        if (slot >= 0 && index == slot.ToString(System.Globalization.CultureInfo.InvariantCulture) && mode == "GEM_" + delay) box.SelectedIndex = 4 + slot;
    }
}
