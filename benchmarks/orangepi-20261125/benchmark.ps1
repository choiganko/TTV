$ErrorActionPreference='Stop'
$dir=$PSScriptRoot
$base='http://192.168.219.101:8080'
$client=[Net.Http.HttpClient]::new([Net.Http.HttpClientHandler]@{UseProxy=$false})
$client.Timeout=[TimeSpan]::FromSeconds(65)
try{
foreach($ep in 'health','props','v1/models'){
try{$client.GetStringAsync("$base/$ep").GetAwaiter().GetResult() | Set-Content "$dir/$($ep.Replace('/','-')).json" -Encoding utf8}catch{Write-Output "$ep unavailable"}
}
$src=Get-Content 'C:/Users/7600/Documents/Codex/TTV-OrangePi-20261125/TTV/app/src/main/java/com/example/ttv/ReplySuggester.kt' -Raw -Encoding UTF8
$instruction=[regex]::Match($src,'REPLY_INSTRUCTION = """(.*?)"""').Groups[1].Value
if(!$instruction){throw 'Missing instruction'}
$inputs=@('검사실은 2층입니다.','결과 설명은 전화가 아니라 대면 진료로 진행됩니다.','안내드린 금요일이 아니라 다음 주 월요일에 방문하셔야 합니다.','검사 결과 상담 예약은 유지되지만 다음 주 월요일에는 이용할 수 없습니다.','검사에 필요한 서류는 신분증... 아니, 정확히는 진료의뢰서입니다.')
$rows=[Collections.Generic.List[object]]::new()
foreach($round in 1..3){
foreach($i in 0..4){
$body=@{messages=@(@{role='user';content=$instruction+[char]10+[char]10+'상대방 발화: '+$inputs[$i]});temperature=0;top_k=1;max_tokens=160;stream=$false}|ConvertTo-Json -Depth 5 -Compress
$content=[Net.Http.StringContent]::new($body,[Text.Encoding]::UTF8,'application/json')
$watch=[Diagnostics.Stopwatch]::StartNew()
$response=$null
try{
$response=$client.PostAsync("$base/v1/chat/completions",$content).GetAwaiter().GetResult()
$raw=$response.Content.ReadAsStringAsync().GetAwaiter().GetResult()
$watch.Stop()
$envelope=$raw|ConvertFrom-Json
$text=$envelope.choices[0].message.content
$valid=$false;$count=0
try{$parsed=$text|ConvertFrom-Json -ErrorAction Stop;$valid=$parsed -is [pscustomobject] -and $parsed.'추천답변' -is [array];$count=@($parsed.'추천답변'|Where-Object {$_ -is [string]}).Count}catch{}
$row=[pscustomobject]@{round=$round;case=($i+1);input=$inputs[$i];seconds=$watch.Elapsed.TotalSeconds;http_status=[int]$response.StatusCode;valid_json=$valid;candidate_count=$count;completion_tokens=$envelope.usage.completion_tokens;finish_reason=$envelope.choices[0].finish_reason;model=$envelope.model;output=$text;server_timings=$envelope.timings;completed_at=(Get-Date).ToString('o')}
$rows.Add($row)
$raw|Set-Content "$dir/response-$round-$($i+1).json" -Encoding utf8
"round=$round case=$($i+1) seconds=$([Math]::Round($row.seconds,3)) JSON=$valid candidates=$count"
}finally{$content.Dispose();if($response){$response.Dispose()};$rows|ConvertTo-Json -Depth 10|Set-Content "$dir/results.json" -Encoding utf8}
}
}
$secs=@($rows.seconds)
$summary=[pscustomobject]@{endpoint=$base;model=$rows[0].model;cases=5;rounds=3;requests=$rows.Count;mean_seconds=($secs|Measure-Object -Average).Average;min_seconds=($secs|Measure-Object -Minimum).Minimum;max_seconds=($secs|Measure-Object -Maximum).Maximum;first_request_seconds=$secs[0];first_round_mean_seconds=(@($rows|Where-Object round -eq 1).seconds|Measure-Object -Average).Average;valid_json_count=@($rows|Where-Object valid_json).Count;three_candidates_count=@($rows|Where-Object candidate_count -eq 3).Count;clock='Windows Stopwatch, HTTP request to full response body, over LAN';generation='temperature=0, top_k=1, max_tokens=160, stream=false'}
$summary|ConvertTo-Json|Set-Content "$dir/summary.json" -Encoding utf8
$summary|ConvertTo-Json
}finally{$client.Dispose()}
