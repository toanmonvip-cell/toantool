using System;
using System.Collections.Generic;
using System.Windows.Forms;

internal static class TradeReviveOptions
{
    internal const string ModeKey = "cfg_trade_gem_revive";
    internal const string VillageKey = "cfg_trade_village";
    static readonly string[] Seconds = { "1", "5", "10" };
    static readonly string[] Extra = { "Về làng", "1 giây · Ngọc", "5 giây · Ngọc", "10 giây · Ngọc" };

    // Called once for the trade panel, before B.c loads a character's settings.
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
        int slot = Array.IndexOf(Seconds, delay);
        if (slot >= 0 && mode == "GEM_" + delay) box.SelectedIndex = 4 + slot;
    }
}
