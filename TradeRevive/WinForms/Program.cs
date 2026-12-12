using System;
using System.Collections.Generic;
using System.IO;
using System.Linq;
using System.Reflection;
using System.Security.Cryptography;
using System.Windows.Forms;

// Offline integration check. Never start a game, save account data or touch SQLite.
class Program
{
    const BindingFlags F = BindingFlags.Instance | BindingFlags.Public | BindingFlags.NonPublic;
    static readonly string[] Keys = { "db_hs", "db_hs_sec", TradeReviveOptions.ModeKey, TradeReviveOptions.VillageKey };
    static readonly string[] Modes = { "LEGACY","LEGACY","LEGACY","LEGACY","GEM_1","GEM_5","GEM_10" };

    [STAThread] static int Main(string[] args)
    {
        try { Run(args); return 0; }
        catch (Exception ex)
        {
            // Avoid exposing local paths or client-specific data in shared logs.
            Console.Error.WriteLine("FAIL " + ex.GetBaseException().GetType().Name);
            return 1;
        }
    }

    static void Run(string[] args)
    {
        Console.OutputEncoding = new System.Text.UTF8Encoding(false);
        Directory.SetCurrentDirectory(AppDomain.CurrentDomain.BaseDirectory);
        if (File.Exists("Tool Xiang.exe") || File.Exists("TOOLTOAN.exe"))
            throw new InvalidOperationException("Run the check outside the game folder");
        string path = Path.Combine(AppDomain.CurrentDomain.BaseDirectory,"Tool Xiang.Runtime.dll");
        using (var sha = SHA256.Create())
        {
            string digest = BitConverter.ToString(sha.ComputeHash(File.ReadAllBytes(path))).Replace("-","").ToLowerInvariant();
            if (digest != "d76edc920b1a72d4cde6e8363c277f4b57ad7bdd9af3fdcbc0b5d6c41550398e"
                && !(Type.GetType("Mono.Runtime") != null && digest == "0cfa1e4829e240972617f8140c096d2f7824c2b1b5f8356f83d5c1d7d78d1a86"))
                throw new InvalidDataException("Wrong DLL version");
        }
        var assembly = Assembly.LoadFrom(path);
        Type type = assembly.GetType("a.d", true);
        var trade = Enum.ToObject(assembly.GetType("C.c", true), 9);
        var apply = type.GetMethod("A", F, null, new[]{typeof(object),typeof(EventArgs)}, null);
        var merge = assembly.GetType("C.b",true).GetMethod("J", BindingFlags.Static |
            BindingFlags.Public | BindingFlags.NonPublic, null, new[]{typeof(string),typeof(string)}, null);
        bool read = args.Length == 1 && args[0] == "--read";
        var lines = read ? File.ReadAllLines("options.txt") : new string[7];
        if (lines.Length != 7) throw new InvalidDataException();
        foreach (int i in new[]{4,0,5,1,6,2,3})
        {
            // Start legacy choices with a prior gem selection, and vice versa.
            string previous = read ? lines[i] : i < 4
                ? "db_hs=1;db_hs_sec=5;cfg_trade_gem_revive=GEM_5;cfg_trade_village=0"
                : "db_hs=0;db_hs_sec=1";
            string marker = "stand=" + (i % 2);
            string row = marker + ";" + previous;
            using (var form = (Form)Activator.CreateInstance(type,F,null,new[]{trade,"TEST",row},null))
            {
                var box = TradeReviveOptions.BindTradeForm(form);
                if (!read) box.SelectedIndex = i;
                if (box.SelectedIndex != i) throw new Exception("Reload failed at " + i);
                string label = box.Text;
                int calls = 0;
                EventHandler consumer = (sender,e) => {
                    string raw = (string)type.GetField("string_0", F).GetValue(form);
                    row = (string)merge.Invoke(null, new object[]{row,raw});
                    ++calls;
                };
                type.GetMethod("add_Event_0", F).Invoke(form,new object[]{consumer});
                apply.Invoke(form,new object[]{form,EventArgs.Empty});
                if (calls != 1 || !row.Split(';').Contains(marker)) throw new Exception("Row merge failed");
                var map = row.Split(';').Where(v=>v.Contains("=")).Select(v=>v.Split(new[]{'='},2))
                    .ToDictionary(p=>p[0],p=>p[1]);
                if (map[TradeReviveOptions.VillageKey] != (i == 3 ? "1" : "0")
                    || map[TradeReviveOptions.ModeKey] != Modes[i]) throw new Exception("Mode mismatch");
                if (i != 3)
                {
                    int slot = i < 3 ? i : i - 4;
                    if (map["db_hs"] != slot.ToString() || map["db_hs_sec"] != new[]{"1","5","10"}[slot])
                        throw new InvalidDataException("Delay mismatch");
                }
                string output = string.Join(";", Keys.Select(k=>k+"="+map[k]));
                if (read && lines[i]!=output) throw new Exception("Round trip failed");
                lines[i] = output;
                Console.WriteLine(label+" -> "+output);
            }
        }
        if (!read) using (var file = new StreamWriter(new FileStream("options.txt", FileMode.CreateNew, FileAccess.Write)))
            foreach (var line in lines) file.WriteLine(line);
        Console.WriteLine(read ? "PASS reload 7" : "PASS save 7");
    }
}
