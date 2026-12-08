Option Explicit
Dim sh, fs, carpeta, script
Set sh = CreateObject("WScript.Shell")
Set fs = CreateObject("Scripting.FileSystemObject")
carpeta = fs.GetParentFolderName(WScript.ScriptFullName)
script = fs.BuildPath(carpeta, "Preparar-sistema.ps1")
sh.Run "powershell.exe -STA -NoProfile -ExecutionPolicy Bypass -WindowStyle Hidden -File """ & script & """ -Grafico", 0, False
