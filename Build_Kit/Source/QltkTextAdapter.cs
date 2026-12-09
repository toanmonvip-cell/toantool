using System;
using System.Collections.Generic;
using System.Data;
using System.Data.Common;
using System.Linq;
using System.Text.RegularExpressions;

namespace LocalDataRecovery
{
    // Candidate for an explicitly approved, nullable TEXT-only mapping.
    // No inference of original QLTK field meanings, migrations or provisioning.
    public sealed class QltkTextMapping
    {
        internal readonly string Table, Key;
        internal readonly string[] Columns;
        static string Identifier(string value) {
            if(value==null || !Regex.IsMatch(value,@"\A[A-Za-z_][A-Za-z0-9_]*\z"))
                throw new ArgumentException("Invalid SQL identifier");
            return value;
        }
        public QltkTextMapping(string table,string key,IReadOnlyDictionary<string,string> fields) {
            Table=Identifier(table);Key=Identifier(key);
            if(fields==null || fields.Count!=11)throw new ArgumentException("Exactly F01 through F11 required");
            Columns=new string[11];
            var unique=new HashSet<string>(StringComparer.OrdinalIgnoreCase){Key};
            for(int i=0;i<11;i++){
                string value;
                if(!fields.TryGetValue("F"+(i+1).ToString("D2",System.Globalization.CultureInfo.InvariantCulture),out value))
                    throw new ArgumentException("Incomplete field mapping");
                Columns[i]=Identifier(value);
                if(!unique.Add(Columns[i]))throw new ArgumentException("Duplicate physical column");
            }
        }
        internal static string Q(string s){return "\""+s+"\"";}
    }

    public sealed class QltkTextRecord
    {
        public string Id {get;}
        private readonly string[] values;
        public QltkTextRecord(string id,IEnumerable<string> fields){
            if(String.IsNullOrWhiteSpace(id))throw new ArgumentException("Stable record identity required");
            if(fields==null)throw new ArgumentNullException(nameof(fields));
            values=fields.ToArray();if(values.Length!=11)throw new ArgumentException("Eleven values required");
            Id=id;
        }
        public string[] CopyFields(){return (string[])values.Clone();}
        internal bool Same(QltkTextRecord other){
            return other!=null && String.Equals(Id,other.Id,StringComparison.Ordinal) &&
                values.SequenceEqual(other.values,StringComparer.Ordinal);
        }
    }

    // Caller must use a factory opening an existing, verified local database.
    // Restrict deployment to an approved exact schema, binary key collation,
    // no triggers or cascading effects; all writers cooperate via one host.
    public sealed class QltkTextAdapter
    {
        readonly RecoveryHost host;readonly Func<DbConnection> factory;readonly QltkTextMapping map;
        readonly string select;
        public QltkTextAdapter(RecoveryHost host,Func<DbConnection> openExisting,QltkTextMapping mapping){
            this.host=host??throw new ArgumentNullException(nameof(host));
            factory=openExisting??throw new ArgumentNullException(nameof(openExisting));
            map=mapping??throw new ArgumentNullException(nameof(mapping));
            select="SELECT "+Q(map.Key)+","+String.Join(",",map.Columns.Select(Q))+" FROM "+Q(map.Table)+" WHERE "+Q(map.Key)+"=@id COLLATE BINARY";
        }
        static string Q(string s){return QltkTextMapping.Q(s);}
        static void Bind(DbCommand c,string name,string value){
            var p=c.CreateParameter();p.ParameterName=name;p.DbType=DbType.String;p.Value=(object)value??DBNull.Value;c.Parameters.Add(p);
        }
        DbConnection Open(){
            var c=factory();if(c==null)throw new InvalidOperationException("Missing connection");
            try{if(c.State!=ConnectionState.Open)c.Open();return c;}catch{c.Dispose();throw;}
        }
        static void Exec(DbConnection c,string sql){using(var q=c.CreateCommand()){q.CommandText=sql;q.ExecuteNonQuery();}}
        // Deliberately reject any unapproved type or extra column; do not migrate.
        void Validate(DbConnection c){
            var seen=new HashSet<string>(StringComparer.OrdinalIgnoreCase);
            using(var q=c.CreateCommand()){
                q.CommandText="PRAGMA table_info("+Q(map.Table)+")";
                using(var r=q.ExecuteReader()){
                    while(r.Read()){
                        string name=Convert.ToString(r["name"]),type=Convert.ToString(r["type"]);
                        bool key=String.Equals(name,map.Key,StringComparison.OrdinalIgnoreCase);
                        if(!seen.Add(name)||!String.Equals(type,"TEXT",StringComparison.OrdinalIgnoreCase)||
                            (key?Convert.ToInt32(r["pk"])!=1:Convert.ToInt32(r["pk"])!=0))
                            throw new InvalidOperationException("Unsupported schema");
                    }
                }
            }
            if(seen.Count!=12||!seen.Contains(map.Key)||map.Columns.Any(s=>!seen.Contains(s)))throw new InvalidOperationException("Mapping does not match table");
            using(var q=c.CreateCommand()){
                q.CommandText="SELECT count(*) FROM sqlite_master WHERE type='trigger' AND tbl_name=@table COLLATE NOCASE";
                Bind(q,"@table",map.Table);
                if(Convert.ToInt64(q.ExecuteScalar())!=0)throw new InvalidOperationException("Triggers require a reviewed adapter");
            }
            // Foreign keys declared by this table are outside this candidate.
            using(var q=c.CreateCommand()){
                q.CommandText="PRAGMA foreign_key_list("+Q(map.Table)+")";
                using(var r=q.ExecuteReader())if(r.Read())throw new InvalidOperationException("Foreign keys require review");
            }
        }
        QltkTextRecord Read(DbConnection c,string id){
            using(var q=c.CreateCommand()){
                q.CommandText=select;Bind(q,"@id",id);
                using(var r=q.ExecuteReader()){
                    if(!r.Read())return null;
                    string key=r.GetString(0);var fields=new string[11];
                    for(int i=0;i<11;i++){
                        object v=r.GetValue(i+1);
                        if(v!=DBNull.Value && !(v is string))throw new InvalidOperationException("Non-text value");
                        fields[i]=v==DBNull.Value?null:(string)v;
                    }
                    if(r.Read()||!String.Equals(key,id,StringComparison.Ordinal))throw new InvalidOperationException("Invalid stable identity");
                    return new QltkTextRecord(key,fields);
                }
            }
        }
        static bool Same(QltkTextRecord a,QltkTextRecord b){return a==null?b==null:a.Same(b);}
        public QltkTextRecord ReadCurrent(string id){
            using(var c=Open()){Validate(c);return Read(c,id);}
        }
        // expected=null => insert only; desired=null => delete only.
        // Restoring a deleted record is an explicit insert with the retained record,
        // not blind replay of a journal marker. Rename is not supported.
        public RecoveryTransactionResult Apply(string id,QltkTextRecord expected,QltkTextRecord desired,Func<QltkTextRecord,bool> publish){
            if(String.IsNullOrWhiteSpace(id)||publish==null||(expected==null&&desired==null)||
                (expected!=null&&expected.Id!=id)||(desired!=null&&desired.Id!=id))
                throw new ArgumentException("Invalid record mutation");
            return host.Execute(new[]{id},()=>{
                var snapshot=ReadCurrent(id);
                if(!Same(snapshot,expected))throw new InvalidOperationException("Stale snapshot");
                return snapshot;
            },snapshot=>{
                using(var c=Open()){
                    Exec(c,"BEGIN IMMEDIATE");
                    try{
                        Validate(c);
                        if(!Same(Read(c,id),snapshot))throw new InvalidOperationException("Concurrent change");
                        using(var q=c.CreateCommand()){
                            Bind(q,"@id",id);
                            if(desired==null)q.CommandText="DELETE FROM "+Q(map.Table)+" WHERE "+Q(map.Key)+"=@id COLLATE BINARY";
                            else{
                                var v=desired.CopyFields();var names=Enumerable.Range(0,11).Select(i=>"@v"+i).ToArray();
                                for(int i=0;i<11;i++)Bind(q,names[i],v[i]);
                                q.CommandText=snapshot==null?
                                  "INSERT INTO "+Q(map.Table)+"("+Q(map.Key)+","+String.Join(",",map.Columns.Select(Q))+") VALUES(@id,"+String.Join(",",names)+")":
                                  "UPDATE "+Q(map.Table)+" SET "+String.Join(",",map.Columns.Select((s,i)=>Q(s)+"="+names[i]))+" WHERE "+Q(map.Key)+"=@id COLLATE BINARY";
                            }
                            if(q.ExecuteNonQuery()!=1)throw new InvalidOperationException("Unexpected row count");
                        }
                        if(!Same(Read(c,id),desired))throw new InvalidOperationException("Write verification failed");
                        Exec(c,"COMMIT");return RecoveryCommitOutcome.VerifiedCommit;
                    }catch{try{Exec(c,"ROLLBACK");}catch{}return RecoveryCommitOutcome.Unknown;}
                }
            },(snapshot,outcome)=>{
                if(outcome!=RecoveryCommitOutcome.VerifiedCommit)return false;
                var actual=ReadCurrent(id);
                return Same(actual,desired)&&publish(actual);
            });
        }
    }
}
