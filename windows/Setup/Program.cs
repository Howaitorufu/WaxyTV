using System.Diagnostics;
using System.IO.Compression;
using System.Reflection;
using Microsoft.Win32;

static class Installer {
 [STAThread] static int Main(string[] args){
  ApplicationConfiguration.Initialize();
  bool test=args.SequenceEqual(new[]{"--test"});
  string root=Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.LocalApplicationData),"Programs",test?"WaxyTV-Test-519":"WaxyTV");
  string stage=Path.Combine(root,Guid.NewGuid().ToString("N"));
  try{
   if(!test && MessageBox.Show("Installer WaxyTV 0.5.19 pour ce compte Windows ?\n"+root,"WaxyTV",MessageBoxButtons.OKCancel)!=DialogResult.OK)return 1;
   Directory.CreateDirectory(stage);
   using(var zip=new ZipArchive(Assembly.GetExecutingAssembly().GetManifestResourceStream("app.zip")!))
    zip.ExtractToDirectory(stage);
   string exe=Path.Combine(stage,"WaxyTV.exe");
   if(FileVersionInfo.GetVersionInfo(exe).FileVersion!="0.5.19.0")throw new InvalidDataException();

   if(!test&&!Directory.Exists(Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.ProgramFilesX86),"Microsoft","EdgeWebView","Application"))){
    using var web=Process.Start(Path.Combine(stage,"WebView2.exe"),"/silent /install")!;
    web.WaitForExit();
    if(web.ExitCode!=0)throw new IOException();
   }
   var entry=test?Path.Combine(root,"Test.lnk"):Path.Combine(Environment.GetFolderPath(Environment.SpecialFolder.Programs),"WaxyTV.lnk");
   dynamic shell=Activator.CreateInstance(Type.GetTypeFromProgID("WScript.Shell")!)!;
   dynamic shortcut=shell.CreateShortcut(entry);
   shortcut.TargetPath=exe;shortcut.WorkingDirectory=stage;shortcut.Save();
   if(test){
    if(!File.Exists(entry)||shell.CreateShortcut(entry).TargetPath!=exe)return 3;
    File.WriteAllText(Path.Combine(root,"installed.txt"),exe);
    return 0;
   }
   using var reg=Registry.CurrentUser.CreateSubKey(@"Software\Microsoft\Windows\CurrentVersion\Uninstall\WaxyTV");
   reg.SetValue("DisplayName","WaxyTV");reg.SetValue("DisplayVersion","0.5.19");
   reg.SetValue("DisplayIcon",exe);
   reg.SetValue("UninstallString","\""+exe+"\" --uninstall");
   using(var running=new Mutex(false,"WaxyTV.Windows")){
    if(!running.WaitOne(15000)){MessageBox.Show("Fermez WaxyTV puis ouvrez le raccourci du menu Démarrer.");return 0;}
    running.ReleaseMutex();
   }
   Process.Start(new ProcessStartInfo(exe){UseShellExecute=true});
   return 0;
  }catch{if(!test)MessageBox.Show("Installation impossible. Vérifiez WebView2 et les droits du compte.");return 2;}
 }
}