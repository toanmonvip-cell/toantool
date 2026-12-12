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
        Type type = Assembly.LoadFrom(path).GetType("B.c",true);
        var save = type.GetMethod("A",F,null,Type.EmptyTypes,null);
        var load = type.GetMethod("A",F,null,new[]{typeof(IDictionary<string,string>)},null);
        bool read = args.Length == 1 && args[0] == "--read";
        var lines = read ? File.ReadAllLines("options.txt") : new string[7];
        if (lines.Length != 7) throw new InvalidDataException();
        using (var panel = (Control)Activator.CreateInstance(type,F,null,new object[]{true},null))
        {
            var box = (ComboBox)type.GetProperty("CboHoiSinhBuon",F).GetValue(panel);
            TradeReviveOptions.Attach(box);
            foreach (int i in new[]{4,0,5,1,6,2,3})
            {
                if (read)
                {
                    var values = lines[i].Split(';').Select(v=>v.Split('=')).ToDictionary(p=>p[0],p=>p[1]);
                    load.Invoke(panel,new object[]{values});
                    TradeReviveOptions.Restore(box,values);
                    if (box.SelectedIndex != i) throw new Exception("Reload failed at " + i);
                }
                else box.SelectedIndex = i;
                var map = (Dictionary<string,string>)save.Invoke(panel,null);
                var original = new Dictionary<string,string>(map);
                TradeReviveOptions.Save(box,map);
                foreach (var pair in original)
                    if (map[pair.Key] != pair.Value)
                        throw new InvalidDataException("Unexpected change to a native field");
                if (map[TradeReviveOptions.VillageKey] != (i == 3 ? "1" : "0"))
                    throw new InvalidDataException("Village flag mismatch");
                if (i != 3)
                {
                    int slot = i < 3 ? i : i - 4;
                    if (map["db_hs"] != slot.ToString() || map["db_hs_sec"] != new[]{"1","5","10"}[slot])
                        throw new InvalidDataException("Delay mismatch");
                }
                if (map[TradeReviveOptions.ModeKey] != Modes[i]) throw new Exception("Mode mismatch");
                string output = string.Join(";", Keys.Select(k=>k+"="+map[k]));
                if (read && lines[i]!=output) throw new Exception("Round trip failed");
                lines[i] = output;
                Console.WriteLine(box.Text+" -> "+output);
            }
        }
        if (!read) using (var file = new StreamWriter(new FileStream("options.txt", FileMode.CreateNew, FileAccess.Write)))
            foreach (var line in lines) file.WriteLine(line);
        Console.WriteLine(read ? "PASS reload 7" : "PASS save 7");
    }
}
