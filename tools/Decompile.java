import jadx.api.*;
import java.io.File;
import java.nio.file.*;
import java.util.*;
public class Decompile {
  public static void main(String[] names) throws Exception {
    Path output = Path.of(System.getProperty("output", ".tmp/decompile"));
    Files.createDirectories(output);
    JadxArgs args=new JadxArgs();
    args.setInputFile(new File(System.getProperty("apk", "evidence/SystemUI.apk")));
    args.setSkipResources(true); args.setThreadsCount(4); args.setShowInconsistentCode(true);
    try(JadxDecompiler d=new JadxDecompiler(args)) {
      d.load();
      for(String name:names) {
        JavaClass c=d.searchJavaClassByOrigFullName(name);
        if(c==null) { System.out.println("MISSING "+name); continue; }
        Files.writeString(output.resolve(name+".java"),c.getCode());
        System.out.println("SAVED "+name);
      }
    }
  }
}
