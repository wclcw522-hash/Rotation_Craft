# 把 _wiki-staging 的内容推到 GitHub Wiki
#
# 【前提】作者已经在仓库的 Wiki 页面上**手动创建过至少一个页面**。
#   GitHub 的 Wiki 是一个独立仓库（More_Balls.wiki.git），
#   在创建首页之前它并不存在 —— clone 会报 Repository not found。
#
# 用法：
#   powershell -File tools\push-wiki.ps1
#
# 说明：
#   · Wiki 仓库的默认分支是 master（不是 main）
#   · 页面名 = 文件名（Home.md → 页面「Home」）
#   · _wiki-staging 的内容与仓库里的 docs/ 同源，本脚本会先自动同步

# 刻意用 Continue 而不是 Stop：
# git 在正常运行时也会往 stderr 输出（例如切分支时的 "Already on 'master'"），
# 一旦是 Stop，脚本会在第一次 git 调用就中断。这里改成由 $LASTEXITCODE 自己判断成败。
$ErrorActionPreference = 'Continue'

$arc      = 'E:\ds用\ds写的mod\通用-物品与方块\[26.2旋转工艺]_Rotation_Craft'
$docsDir  = "$arc\docs"
$staging  = "$arc\_wiki-staging"
$cloneDir = "$arc\_wiki-clone"
$repo     = 'https://github.com/wclcw522-hash/Rotation_Craft.wiki.git'
$author   = 'wclcw522-hash'
$email    = 'wclcw522-hash@users.noreply.github.com'

if (-not (Test-Path -LiteralPath $staging)) { throw "找不到暂存目录：$staging" }

# ⓪ 先把仓库 docs/ 的改动同步到 staging —— docs/ 是源，staging 只是推送用的中转
if (Test-Path -LiteralPath $docsDir) {
    Write-Host '0. 从 docs/ 同步到暂存目录...'
    Get-ChildItem -LiteralPath $docsDir -File | ForEach-Object {
        Copy-Item -LiteralPath $_.FullName -Destination $staging -Force
        Write-Host ('   ' + $_.Name)
    }
}

# ① 取 Wiki 仓库：已 clone 过就就地 pull，不要删库重拉
#    （删库重拉会把作者直接在 Wiki 网页上改的内容整份丢掉）
Write-Host '1. 取 Wiki 仓库...'
if (Test-Path -LiteralPath (Join-Path $cloneDir '.git')) {
    Write-Host '   (已存在，就地 pull)'
    & git -C $cloneDir remote set-url origin $repo *> $null
    & git -C $cloneDir fetch origin *> $null
    & git -C $cloneDir checkout master *> $null
    & git -C $cloneDir pull --no-edit origin master *> $null
} else {
    if (Test-Path -LiteralPath $cloneDir) { Remove-Item -LiteralPath $cloneDir -Recurse -Force }
    & git clone $repo $cloneDir
}

if (-not (Test-Path -LiteralPath (Join-Path $cloneDir '.git'))) {
    Write-Host ''
    Write-Host 'X 取不到 Wiki 仓库 —— 多半是 Wiki 还没初始化。' -ForegroundColor Red
    Write-Host '  请先在浏览器里打开：' -ForegroundColor Yellow
    Write-Host '  https://github.com/wclcw522-hash/Rotation_Craft/wiki' -ForegroundColor Yellow
    Write-Host '  点「Create the first page」，随便写个标题保存。' -ForegroundColor Yellow
    exit 1
}

# ② 备份现有的 Home.md（作者可能自己改过）
Write-Host '2. 备份现有 Home.md...'
$homePath = Join-Path $cloneDir 'Home.md'
$ownerHome = $null
if (Test-Path -LiteralPath $homePath) {
    $ownerHome = [System.IO.File]::ReadAllText($homePath, [System.Text.Encoding]::UTF8)
    # 去掉上一轮我们自己追加的「--- + 目录」，只留作者原文，避免每推一次叠一层
    $marker = "`n`n---`n"
    $idx = $ownerHome.IndexOf($marker)
    if ($idx -ge 0) { $ownerHome = $ownerHome.Substring(0, $idx) }
}

# ③ 只覆盖本脚本负责的页面，其它原样保留
$owned = @('Home.md', '热量系统.md', '球与词条.md', '弩-附魔-收纳袋.md', '药水效果.md', '成就.md', '球堆.md', '流星锤.md', '狗与球.md', '配置项.md')

Write-Host '3. 复制暂存内容...'
$pages = Get-ChildItem -LiteralPath $staging -File | Where-Object { $owned -contains $_.Name }
foreach ($p in $pages) {
    if ($p.Name -eq 'Home.md' -and -not [string]::IsNullOrWhiteSpace($ownerHome)) {
        $mine = [System.IO.File]::ReadAllText($p.FullName, [System.Text.Encoding]::UTF8)
        $mineBody = (($mine -split "`n") | Select-Object -Skip 1) -join "`n"
        $merged = $ownerHome.TrimEnd() + "`n`n---`n" + $mineBody
        [System.IO.File]::WriteAllText($homePath, $merged, (New-Object System.Text.UTF8Encoding($false)))
        Write-Host '   Home.md (已保留作者原文，目录接在后面)'
    } else {
        Copy-Item -LiteralPath $p.FullName -Destination $cloneDir -Force
        Write-Host ('   ' + $p.Name)
    }
}
Write-Host '   (其余页面原样保留)'

# ④ 提交
Write-Host '4. 提交...'
& git -C $cloneDir add -A
$changed = & git -C $cloneDir status --porcelain
if (-not $changed) {
    Write-Host '   (Wiki 内容无变化，无需推送)' -ForegroundColor Green
    exit 0
}
& git -C $cloneDir -c "user.name=$author" -c "user.email=$email" commit -m '同步详细资料页（与仓库 docs/ 同源）' *> $null

# ⑤ 推送
Write-Host '5. 推送...'
& git -C $cloneDir push origin master
if ($LASTEXITCODE -ne 0) {
    Write-Host 'X 推送失败，检查凭据或分支名（Wiki 默认分支是 master）' -ForegroundColor Red
    exit 1
}

Write-Host ''
Write-Host ('完成 —— 共推送 ' + $pages.Count + ' 个页面') -ForegroundColor Green
Write-Host 'https://github.com/wclcw522-hash/Rotation_Craft/wiki'