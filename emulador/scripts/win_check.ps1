$p = @('C:\Users\server\AppData\Local\Android\Sdk','C:\Users\server\AppData\Local\Android','C:\Users\Public\AppData\Local\Android\Sdk','C:\Program Files\Android','C:\Program Files (x86)\Android','C:\Android','C:\Users\server\.android','C:\Program Files\Android\Android Studio')
foreach ($x in $p) { '{0} => {1}' -f $x, (Test-Path -LiteralPath $x) }
'adt* en C:\ : ' + ((Get-ChildItem -Path 'C:\' -Directory -Filter 'adt*' -ErrorAction SilentlyContinue | Select-Object -ExpandProperty FullName) -join ', ')
'adb en PATH: ' + ((Get-Command adb -ErrorAction SilentlyContinue).Source)
'emulator en PATH: ' + ((Get-Command emulator -ErrorAction SilentlyContinue).Source)
'ANDROID_HOME=' + $env:ANDROID_HOME + ' ANDROID_SDK_ROOT=' + $env:ANDROID_SDK_ROOT
