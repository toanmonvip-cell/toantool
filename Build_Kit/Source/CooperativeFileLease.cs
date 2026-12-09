using System;
using System.IO;

namespace LocalDataRecovery
{
    // A fixed, pre-provisioned file in a protected local directory. Never unlink,
    // replace or recreate the file while any process may access the dataset.
    // Cooperative only: all callers must use this SAME file. Not a database ACL.
    internal static class CooperativeFileLease
    {
        internal static FileStream TryAcquire(string path)
        {
            try {
                return new FileStream(path, FileMode.Open, FileAccess.ReadWrite, FileShare.None);
            }
            catch (IOException) { return null; }
            catch (UnauthorizedAccessException) { return null; }
        }
    }
}
