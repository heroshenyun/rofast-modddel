$p = 'd:\opensource\rofast-modddel\doc\polish.md'
$t = [IO.File]::ReadAllText($p)
$fence = '```'
Write-Output ("before fence count: " + [regex]::Matches($t, [regex]::Escape($fence)).Count)
# ``` 换行 + 语言标签 合并到围栏行
$t = [regex]::Replace($t, "(?m)^" + [regex]::Escape($fence) + "\r?\n(java|yaml|json|xml|text)\r?\n", ($fence + '$1' + "`n"))
# 首块 ``` 换行 + 空行 + (字段名 操作符 值)
$t = [regex]::Replace($t, "(?m)^" + [regex]::Escape($fence) + "\r?\n\s*\r?\n\(", ($fence + "text`n("))
[IO.File]::WriteAllText($p, $t)
Write-Output ("after fence count: " + [regex]::Matches($t, [regex]::Escape($fence)).Count)
Select-String -Path $p -Pattern '^```' | ForEach-Object { "$($_.LineNumber): $($_.Line)" }
