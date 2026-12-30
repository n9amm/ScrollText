$ErrorActionPreference = 'Stop'
Set-Location $PSScriptRoot
$v = ((Get-Content gradle.properties | Where-Object { $_ -match '^version=' }) -replace '^version=', '').Trim()
.\gradlew clean build "-Pversion=$v+26.3"
if ($LASTEXITCODE -ne 0) { exit 1 }

$tmp = "$env:TEMP\scrolltext-26.4"
if (Test-Path $tmp) { Remove-Item $tmp -Recurse -Force }
New-Item -ItemType Directory $tmp | Out-Null
Copy-Item src, gradle, gradlew, gradlew.bat, build.gradle, settings.gradle, gradle.properties, LICENSE $tmp -Recurse
$props = "-Pminecraft_version=26.4", "-Pfabric_api_version=0.169.4+26.4", "-Pversion=$v+26.4"

# Find where 26.4 keeps GuiPipeline
Add-Type -AssemblyName System.IO.Compression.FileSystem
function Find-Pipeline {
    foreach ($jar in Get-ChildItem "$env:USERPROFILE\.gradle\caches\fabric-loom", "$tmp\.gradle", "$PSScriptRoot\.gradle" -Recurse -Filter *.jar -ErrorAction SilentlyContinue | Where-Object FullName -like '*26.4*') {
        $zip = [IO.Compression.ZipFile]::OpenRead($jar.FullName)
        $hit = $zip.Entries | Where-Object FullName -like '*/GuiPipeline.class' | Select-Object -First 1
        $zip.Dispose()
        if ($hit) { return $hit.FullName.Replace('.class', '').Replace('/', '.') }
    }
}
$pipeline = Find-Pipeline
if (-not $pipeline) { throw 'GuiPipeline not found' }

foreach ($f in Get-ChildItem "$tmp\src" -Recurse -Filter *.java) {
    $s = [IO.File]::ReadAllText($f.FullName)
    $s = $s -replace '(void (?:extractRenderState|extractWidgetRenderState)\(GuiGraphicsExtractor graphics), int mouseX, int mouseY, float (\w+)\) \{', '$1) { int mouseX = graphics.mouseX(); int mouseY = graphics.mouseY(); float $2 = graphics.partialTicks();'
    $s = $s -replace '\.extractRenderState\(graphics, \w+, \w+, delta\)', '.extractRenderState(graphics)'
    $s = $s -replace '([\w.()]+)\.visible = (\w+);', '$1.setVisible($2);'
    $s = $s.Replace('this.activeDropdown.visible', 'this.activeDropdown.isVisible()')
    $s = $s.Replace('net.minecraft.client.renderer.RenderPipelines', $pipeline).Replace('RenderPipelines.GUI_TEXTURED', 'GuiPipeline.TEXTURED')
    $s = $s.Replace('Target: Minecraft 26.3', 'Target: Minecraft 26.4')
    [IO.File]::WriteAllText($f.FullName, $s)
}

$mixin = (Get-ChildItem "$tmp\src" -Recurse -Filter TooltipRenderMixin.java).FullName
$m = [IO.File]::ReadAllText($mixin)
$m = $m.Replace('boolean extraSpaceAfterFirstLine', 'int extraSpaceAfterFirstLine')
$m = $m.Replace('(extraSpaceAfterFirstLine ? 1 : 0)', 'extraSpaceAfterFirstLine')
$m = $m.Replace('(extraSpaceAfterFirstLine && components.size() > 1 ? 2 : 0)', '0')
[IO.File]::WriteAllText($mixin, $m)

Push-Location $tmp
.\gradlew build $props
$code = $LASTEXITCODE
Pop-Location
if ($code -ne 0) { exit 1 }
Copy-Item "$tmp\build\libs\*.jar" "$PSScriptRoot\build\libs"
Write-Host 'Built both versions.'