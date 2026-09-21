$jarPath = Join-Path $env:USERPROFILE ".m2\repository\org\apache\rocketmq\rocketmq-spring-boot\2.3.1\rocketmq-spring-boot-2.3.1.jar"
Add-Type -AssemblyName System.IO.Compression.FileSystem
$zip = [System.IO.Compression.ZipFile]::OpenRead($jarPath)
$entryName = "META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports"
$e = $zip.Entries | Where-Object { $_.FullName -eq $entryName }
if ($e) {
    $reader = New-Object System.IO.StreamReader($e.Open())
    Write-Host $reader.ReadToEnd()
    $reader.Close()
} else {
    Write-Host "Entry not found"
}
$zip.Dispose()
