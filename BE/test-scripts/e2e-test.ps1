[Console]::OutputEncoding = [System.Text.Encoding]::UTF8
$OutputEncoding = [System.Text.Encoding]::UTF8

$BaseUrl = "http://localhost:8000"
$script:PassCount = 0
$script:TotalCount = 0

function Invoke-Api {
    param(
        [string]$Method,
        [string]$Path,
        [string]$Token = "",
        [object]$Body = $null
    )

    $headers = @{}
    if ($Token) {
        $headers["Authorization"] = "Bearer $Token"
    }

    $params = @{
        Uri             = "$BaseUrl$Path"
        Method          = $Method
        Headers         = $headers
        UseBasicParsing = $true
        TimeoutSec      = 15
    }

    if ($null -ne $Body) {
        $jsonStr = if ($Body -is [string]) { $Body } else { $Body | ConvertTo-Json -Depth 10 -Compress }
        $params["ContentType"] = "application/json; charset=utf-8"
        $params["Body"] = [System.Text.Encoding]::UTF8.GetBytes($jsonStr)
    }

    try {
        $resp = Invoke-WebRequest @params
        $raw = ""
        if ($null -ne $resp.RawContentStream -and $resp.RawContentStream.Length -gt 0) {
            $raw = [System.Text.Encoding]::UTF8.GetString($resp.RawContentStream.ToArray())
        } elseif ($resp.Content) {
            $raw = $resp.Content
        }
        $parsed = $null
        if ($raw) {
            try { $parsed = $raw | ConvertFrom-Json } catch {}
        }
        return @{
            StatusCode = [int]$resp.StatusCode
            Body       = $raw
            Json       = $parsed
        }
    } catch [System.Net.WebException] {
        $webResp = $_.Exception.Response
        if ($null -eq $webResp) {
            return @{
                StatusCode = 0
                Body       = $_.Exception.Message
                Json       = $null
            }
        }
        $code = [int]$webResp.StatusCode
        $stream = $webResp.GetResponseStream()
        $reader = New-Object System.IO.StreamReader($stream, [System.Text.Encoding]::UTF8)
        $raw = $reader.ReadToEnd()
        $parsed = $null
        if ($raw) {
            try { $parsed = $raw | ConvertFrom-Json } catch {}
        }
        return @{
            StatusCode = $code
            Body       = $raw
            Json       = $parsed
        }
    }
}

function Assert-Test {
    param(
        [string]$Name,
        [bool]$Condition,
        $Result = $null
    )
    $script:TotalCount++
    if ($Condition) {
        $script:PassCount++
        Write-Host "[PASS] $Name" -ForegroundColor Green
    } else {
        $detail = if ($null -ne $Result) { " (HTTP $($Result.StatusCode): $($Result.Body))" } else { "" }
        Write-Host "[FAIL] $Name$detail" -ForegroundColor Red
    }
}

# 0. Kiểm tra server đang chạy
$health = Invoke-Api -Method "GET" -Path "/health"
if ($health.StatusCode -ne 200) {
    Write-Host "Hay chay run-be.bat truoc" -ForegroundColor Red
    exit 1
}

$khachToken = ""
$baristaToken = ""
$newUserToken = ""
$createdMenuId = ""

try {
    # ==========================================================
    # 1. Auth
    # ==========================================================
    $rKhach = Invoke-Api -Method "POST" -Path "/auth/login" -Body @{ username = "khach"; password = "123456" }
    $khachOk = ($rKhach.StatusCode -eq 200) -and ($null -ne $rKhach.Json.accessToken) -and ($rKhach.Json.role -eq "USER")
    if ($rKhach.Json.accessToken) { $khachToken = $rKhach.Json.accessToken }
    Assert-Test "1a. Auth: login khach dung -> 200, role USER" $khachOk $rKhach

    $rBarista = Invoke-Api -Method "POST" -Path "/auth/login" -Body @{ username = "barista"; password = "123456" }
    $baristaOk = ($rBarista.StatusCode -eq 200) -and ($null -ne $rBarista.Json.accessToken) -and ($rBarista.Json.role -eq "BARISTA")
    if ($rBarista.Json.accessToken) { $baristaToken = $rBarista.Json.accessToken }
    Assert-Test "1b. Auth: login barista dung -> 200, role BARISTA" $baristaOk $rBarista

    $rBadLogin = Invoke-Api -Method "POST" -Path "/auth/login" -Body @{ username = "khach"; password = "sai_mat_khau" }
    Assert-Test "1c. Auth: sai mat khau -> 401" ($rBadLogin.StatusCode -eq 401) $rBadLogin

    $randUsername = "e2e_user_" + (Get-Random -Minimum 10000 -Maximum 99999)
    $rReg = Invoke-Api -Method "POST" -Path "/auth/register" -Body @{
        username = $randUsername
        password = "123456"
        fullName = "Nguyen Test E2E"
        phone    = "0909888777"
        address  = "123 Le Loi, Q1"
    }
    $regOk = ($rReg.StatusCode -eq 201 -or $rReg.StatusCode -eq 200) -and ($null -ne $rReg.Json.accessToken) -and ($rReg.Json.role -eq "USER")
    if ($rReg.Json.accessToken) { $newUserToken = $rReg.Json.accessToken }
    Assert-Test "1d. Auth: dang ky user moi -> thanh cong, role USER" $regOk $rReg

    # ==========================================================
    # 2. Phân quyền
    # ==========================================================
    $rNoToken = Invoke-Api -Method "GET" -Path "/orders"
    Assert-Test "2a. Phan quyen: GET /orders khong token -> 401" ($rNoToken.StatusCode -eq 401) $rNoToken

    $rKhachPutStore = Invoke-Api -Method "PUT" -Path "/store/status" -Token $khachToken -Body @{ status = "OPEN" }
    Assert-Test "2b. Phan quyen: khach goi PUT /store/status -> 403" ($rKhachPutStore.StatusCode -eq 403) $rKhachPutStore

    $rBaristaOrder = Invoke-Api -Method "POST" -Path "/orders" -Token $baristaToken -Body @{
        customerName    = "Barista Test"
        customerPhone   = "0900000001"
        deliveryAddress = "123 Le Loi, Q1"
        items           = @(@{ foodId = "1"; sizeId = "s1"; toppingIds = @(); quantity = 1; note = "" })
    }
    Assert-Test "2c. Phan quyen: barista goi POST /orders -> 403" ($rBaristaOrder.StatusCode -eq 403) $rBaristaOrder

    # ==========================================================
    # 3. Menu
    # ==========================================================
    $rMenu = Invoke-Api -Method "GET" -Path "/menu" -Token $khachToken
    $menuItems = $rMenu.Json
    $menuHasOptions = ($rMenu.StatusCode -eq 200) -and ($menuItems.Count -eq 7) -and ($null -ne $menuItems[0].sizes) -and ($null -ne $menuItems[0].toppings)
    Assert-Test "3a. Menu: GET /menu tra 7 mon kem sizes/toppings" $menuHasOptions $rMenu

    $rSearch = Invoke-Api -Method "GET" -Path "/menu?q=Cappuccino" -Token $khachToken
    $searchOk = ($rSearch.StatusCode -eq 200) -and ($rSearch.Json.Count -eq 1) -and ($rSearch.Json[0].name -like "*Cappuccino*")
    Assert-Test "3b. Menu: tim q=Cappuccino ra dung 1 mon" $searchOk $rSearch

    $null = Invoke-Api -Method "PATCH" -Path "/menu/2/availability" -Token $baristaToken -Body @{ isAvailable = $false }
    $rMenuKhachAfter = Invoke-Api -Method "GET" -Path "/menu" -Token $khachToken
    $rMenuBaristaAfter = Invoke-Api -Method "GET" -Path "/menu" -Token $baristaToken
    $khachSees2 = @($rMenuKhachAfter.Json | Where-Object { $_.id -eq "2" }).Count -gt 0
    $baristaSees2 = @($rMenuBaristaAfter.Json | Where-Object { $_.id -eq "2" }).Count -gt 0
    Assert-Test "3c. Menu: barista tat mon 2 -> khach khong thay, barista van thay" ((-not $khachSees2) -and $baristaSees2) $rMenuKhachAfter
    $null = Invoke-Api -Method "PATCH" -Path "/menu/2/availability" -Token $baristaToken -Body @{ isAvailable = $true }

    # Lấy giá động từ menu để dùng cho các test sau
    $food1 = $menuItems | Where-Object { $_.id -eq "1" } | Select-Object -First 1
    $s1Price = ($food1.sizes | Where-Object { $_.id -eq "s1" } | Select-Object -First 1).extraPrice
    $s2Price = ($food1.sizes | Where-Object { $_.id -eq "s2" } | Select-Object -First 1).extraPrice
    $t1Price = ($food1.toppings | Where-Object { $_.id -eq "t1" } | Select-Object -First 1).extraPrice

    # ==========================================================
    # 4. Trạng thái quán
    # ==========================================================
    $null = Invoke-Api -Method "PUT" -Path "/store/status" -Token $baristaToken -Body @{ status = "BUSY_15" }
    $rOrderBusy = Invoke-Api -Method "POST" -Path "/orders" -Token $khachToken -Body @{
        customerName    = "Khach Test"
        customerPhone   = "0901234567"
        deliveryAddress = "123 Nguyen Hue, Q1"
        items           = @(@{ foodId = "1"; sizeId = "s1"; toppingIds = @(); quantity = 1; note = "" })
    }
    $busyBlocked = ($rOrderBusy.StatusCode -eq 400) -and ($rOrderBusy.Json.error -eq "STORE_UNAVAILABLE")
    Assert-Test "4a. Trang thai quan: BUSY_15 -> khach dat don bi chan (STORE_UNAVAILABLE)" $busyBlocked $rOrderBusy

    $null = Invoke-Api -Method "PUT" -Path "/store/status" -Token $baristaToken -Body @{ status = "OPEN" }
    $rOrderOpen = Invoke-Api -Method "POST" -Path "/orders" -Token $khachToken -Body @{
        customerName    = "Khach Test"
        customerPhone   = "0901234567"
        deliveryAddress = "123 Nguyen Hue, Q1"
        items           = @(@{ foodId = "1"; sizeId = "s1"; toppingIds = @(); quantity = 1; note = "" })
    }
    $openOrderId = $rOrderOpen.Json.orderId
    Assert-Test "4b. Trang thai quan: dat lai OPEN -> dat don thanh cong" ($rOrderOpen.StatusCode -eq 201) $rOrderOpen

    # ==========================================================
    # 5. Voucher
    # ==========================================================
    $rValOk = Invoke-Api -Method "POST" -Path "/vouchers/validate" -Token $khachToken -Body @{ code = "COFFEE10"; subTotal = 300000 }
    $valOkPass = ($rValOk.StatusCode -eq 200) -and ($rValOk.Json.valid -eq $true) -and ($rValOk.Json.discountAmount -eq 20000)
    Assert-Test "5a. Voucher: COFFEE10 voi subTotal 300000 -> discount 20000 (bi tran)" $valOkPass $rValOk

    $rValFail = Invoke-Api -Method "POST" -Path "/vouchers/validate" -Token $khachToken -Body @{ code = "COFFEE10"; subTotal = 50000 }
    $valFailPass = ($rValFail.StatusCode -eq 200) -and ($rValFail.Json.valid -eq $false)
    Assert-Test "5b. Voucher: COFFEE10 voi subTotal 50000 -> valid=false" $valFailPass $rValFail

    # ==========================================================
    # 6. Đặt đơn và tính tiền
    # ==========================================================
    $vBefore = (Invoke-Api -Method "GET" -Path "/vouchers" -Token $khachToken).Json | Where-Object { $_.code -eq "COFFEE10" } | Select-Object -First 1
    $remBefore = $vBefore.remainingUsage

    $expectedSub = ($food1.basePrice + $s2Price + $t1Price) + ($food1.basePrice + $s1Price)
    $expectedDisc = [Math]::Min([Math]::Floor($expectedSub * 10 / 100), 20000)

    # Gửi kèm shippingFee: 0 để kiểm tra server tự tính phí ship >= 15000
    $orderJsonWithZeroShip = @{
        customerName    = "Khach Tinh Tien"
        customerPhone   = "0901234567"
        deliveryAddress = "789 Nguyen Dinh Chieu, Q3"
        voucherCode     = "COFFEE10"
        shippingFee     = 0
        items           = @(
            @{ foodId = "1"; sizeId = "s2"; toppingIds = @("t1"); quantity = 1; note = "It bot" },
            @{ foodId = "1"; sizeId = "s1"; toppingIds = @(); quantity = 1; note = "" }
        )
    }
    $rCalcOrder = Invoke-Api -Method "POST" -Path "/orders" -Token $khachToken -Body $orderJsonWithZeroShip
    $calcOrder = $rCalcOrder.Json
    $vAfter = (Invoke-Api -Method "GET" -Path "/vouchers" -Token $khachToken).Json | Where-Object { $_.code -eq "COFFEE10" } | Select-Object -First 1

    $calcOk = ($rCalcOrder.StatusCode -eq 201) -and
        ($calcOrder.items.Count -eq 2) -and
        ($calcOrder.subTotal -eq $expectedSub) -and
        ($calcOrder.discountAmount -eq $expectedDisc) -and
        ($calcOrder.shippingFee -ge 15000) -and
        ($calcOrder.totalPrice -eq ($expectedSub - $expectedDisc + $calcOrder.shippingFee)) -and
        ($vAfter.remainingUsage -eq ($remBefore - 1))
    Assert-Test "6. Dat don & tinh tien: 2 dong rieng, dung gia menu, ship >= 15000, tru 1 luot voucher" $calcOk $rCalcOrder
    $cancelableOrderId = $calcOrder.orderId

    # ==========================================================
    # 7. Thiếu size với món có size
    # ==========================================================
    $rNoSize = Invoke-Api -Method "POST" -Path "/orders" -Token $khachToken -Body @{
        customerName    = "Khach Thieu Size"
        customerPhone   = "0901234567"
        deliveryAddress = "123 Le Loi, Q1"
        items           = @(@{ foodId = "1"; toppingIds = @(); quantity = 1; note = "" })
    }
    Assert-Test "7. Thieu size voi mon co size -> 400 SIZE_REQUIRED" ($rNoSize.StatusCode -eq 400 -and $rNoSize.Json.error -eq "SIZE_REQUIRED") $rNoSize

    # ==========================================================
    # 8. State machine
    # ==========================================================
    $rBadTransition = Invoke-Api -Method "PATCH" -Path "/orders/$cancelableOrderId/status" -Token $baristaToken -Body @{ status = "READY" }
    Assert-Test "8a. State machine: NEW -> READY bi chan (400 INVALID_TRANSITION)" ($rBadTransition.StatusCode -eq 400 -and $rBadTransition.Json.error -eq "INVALID_TRANSITION") $rBadTransition

    $rEarlyShipper = Invoke-Api -Method "POST" -Path "/orders/$cancelableOrderId/call-shipper" -Token $baristaToken
    Assert-Test "8b. State machine: call-shipper khi chua READY -> bi tu choi (400)" ($rEarlyShipper.StatusCode -eq 400) $rEarlyShipper

    # ==========================================================
    # 9. Hủy đơn
    # ==========================================================
    $rCancel = Invoke-Api -Method "POST" -Path "/orders/$cancelableOrderId/cancel" -Token $khachToken -Body @{ reason = "Doi y" }
    $vAfterCancel = (Invoke-Api -Method "GET" -Path "/vouchers" -Token $khachToken).Json | Where-Object { $_.code -eq "COFFEE10" } | Select-Object -First 1
    $expectedCancelPrefix = "Kh" + [char]0x00E1 + "ch h" + [char]0x1EE7 + "y:*"
    $cancelOk = ($rCancel.StatusCode -eq 200) -and
        ($rCancel.Json.status -eq "CANCELLED") -and
        ($rCancel.Json.cancelReason -like $expectedCancelPrefix) -and
        ($vAfterCancel.remainingUsage -eq $remBefore)
    Assert-Test "9. Huy don: CANCELLED, cancelReason 'Khach huy:', hoan 1 luot voucher" $cancelOk $rCancel

    # ==========================================================
    # 10. Giao hàng mock (NEW -> PREPARING -> READY -> call-shipper -> DELIVERING -> DELIVERED)
    # ==========================================================
    $rShipOrder = Invoke-Api -Method "POST" -Path "/orders" -Token $khachToken -Body @{
        customerName    = "Khach Giao Hang"
        customerPhone   = "0901234567"
        deliveryAddress = "456 Nguyen Thi Minh Khai, Q3"
        items           = @(
            @{ foodId = "1"; sizeId = "s2"; toppingIds = @("t1"); quantity = 1; note = "It da" },
            @{ foodId = "2"; sizeId = "s1"; toppingIds = @(); quantity = 1; note = "" }
        )
    }
    $shipOrderId = $rShipOrder.Json.orderId

    $null = Invoke-Api -Method "PATCH" -Path "/orders/$shipOrderId/status" -Token $baristaToken -Body @{ status = "PREPARING" }
    $null = Invoke-Api -Method "PATCH" -Path "/orders/$shipOrderId/status" -Token $baristaToken -Body @{ status = "READY" }
    $rCallShip = Invoke-Api -Method "POST" -Path "/orders/$shipOrderId/call-shipper" -Token $baristaToken
    Assert-Test "10a. Giao hang mock: call-shipper -> SEARCHING" ($rCallShip.StatusCode -eq 200 -and $rCallShip.Json.shippingStatus -eq "SEARCHING") $rCallShip

    $sawDelivering = $false
    $sawDelivered = $false
    $lastPoll = $null
    for ($i = 0; $i -lt 25; $i++) {
        Start-Sleep -Seconds 1
        $lastPoll = Invoke-Api -Method "GET" -Path "/orders/$shipOrderId" -Token $khachToken
        $st = $lastPoll.Json.shippingStatus
        if ($st -eq "DELIVERING" -and $lastPoll.Json.driverName -and $lastPoll.Json.driverPhone -and $lastPoll.Json.driverPlate) {
            $sawDelivering = $true
        }
        if ($st -eq "DELIVERED") {
            $sawDelivered = $true
            break
        }
    }
    Assert-Test "10b. Giao hang mock: poll toi da 25s thay DELIVERING (co tai xe) roi DELIVERED" ($sawDelivering -and $sawDelivered) $lastPoll

    # ==========================================================
    # 11. Đánh giá
    # ==========================================================
    $rRateNotDelivered = Invoke-Api -Method "POST" -Path "/orders/$openOrderId/rating" -Token $khachToken -Body @{ stars = 5; comment = "Som" }
    Assert-Test "11a. Danh gia: don chua DELIVERED -> bi tu choi (400)" ($rRateNotDelivered.StatusCode -eq 400) $rRateNotDelivered

    $rRateOk = Invoke-Api -Method "POST" -Path "/orders/$shipOrderId/rating" -Token $khachToken -Body @{ stars = 5; comment = "Rat ngon" }
    Assert-Test "11b. Danh gia: don DELIVERED danh gia 5 sao -> 200" ($rRateOk.StatusCode -eq 200 -and $rRateOk.Json.rating.stars -eq 5) $rRateOk

    $rRateDup = Invoke-Api -Method "POST" -Path "/orders/$shipOrderId/rating" -Token $khachToken -Body @{ stars = 4; comment = "Lan 2" }
    Assert-Test "11c. Danh gia: danh gia lan 2 -> 409" ($rRateDup.StatusCode -eq 409) $rRateDup

    # ==========================================================
    # 12. Đặt lại đơn (Reorder)
    # ==========================================================
    $rReorder1 = Invoke-Api -Method "GET" -Path "/orders/$shipOrderId/reorder" -Token $khachToken
    $reord1Ok = ($rReorder1.StatusCode -eq 200) -and ($rReorder1.Json.items.Count -eq 2) -and ($rReorder1.Json.items[0].sizeId -eq "s2") -and ($rReorder1.Json.items[0].toppingIds -contains "t1")
    Assert-Test "12a. Dat lai don: tra du 2 mon kem sizeId/toppingIds" $reord1Ok $rReorder1

    $null = Invoke-Api -Method "PATCH" -Path "/menu/2/availability" -Token $baristaToken -Body @{ isAvailable = $false }
    $rReorder2 = Invoke-Api -Method "GET" -Path "/orders/$shipOrderId/reorder" -Token $khachToken
    $reord2Ok = ($rReorder2.StatusCode -eq 200) -and ($rReorder2.Json.items.Count -eq 1) -and ($rReorder2.Json.unavailable.Count -eq 1) -and ($rReorder2.Json.unavailable[0].foodId -eq "2")
    Assert-Test "12b. Dat lai don: tat mon 2 -> mon 2 vao danh sach unavailable" $reord2Ok $rReorder2
    $null = Invoke-Api -Method "PATCH" -Path "/menu/2/availability" -Token $baristaToken -Body @{ isAvailable = $true }

    # ==========================================================
    # 13. Quyền sở hữu
    # ==========================================================
    $rOtherDetail = Invoke-Api -Method "GET" -Path "/orders/$shipOrderId" -Token $newUserToken
    Assert-Test "13a. Quyen so huu: user moi goi GET /orders/{id} cua khach -> 403" ($rOtherDetail.StatusCode -eq 403) $rOtherDetail

    $rOtherList = Invoke-Api -Method "GET" -Path "/orders" -Token $newUserToken
    $containsKhachOrder = @($rOtherList.Json | Where-Object { $_.orderId -eq $shipOrderId }).Count -gt 0
    Assert-Test "13b. Quyen so huu: GET /orders cua user moi khong thay don cua khach" ($rOtherList.StatusCode -eq 200 -and (-not $containsKhachOrder)) $rOtherList

    # ==========================================================
    # 14. Webhook idempotent
    # ==========================================================
    $latestOrder = (Invoke-Api -Method "GET" -Path "/orders/$shipOrderId" -Token $khachToken).Json
    $extShipId = $latestOrder.externalShippingId
    $evtId = "E2E_EVT_" + (Get-Random -Minimum 10000 -Maximum 99999)
    $whBody = @{
        eventId            = $evtId
        externalShippingId = $extShipId
        status             = "DELIVERING"
    }
    $rWh1 = Invoke-Api -Method "POST" -Path "/webhooks/shipper" -Body $whBody
    $rWh2 = Invoke-Api -Method "POST" -Path "/webhooks/shipper" -Body $whBody
    $orderAfterWh = (Invoke-Api -Method "GET" -Path "/orders/$shipOrderId" -Token $khachToken).Json
    $skipKeyword = "tr" + [char]0x01B0 + [char]0x1EDB + "c " + [char]0x0111 + [char]0x00F3
    $whOk = ($null -ne $extShipId) -and
        ($rWh1.StatusCode -eq 200) -and
        ($rWh2.StatusCode -eq 200) -and
        ($rWh2.Json.message -like "*$skipKeyword*") -and
        ($orderAfterWh.shippingStatus -eq "DELIVERED")
    Assert-Test "14. Webhook idempotent: gui 2 lan cung eventId -> lan 2 bo qua, trang thai khong doi" $whOk $rWh2
}
finally {
    # DỌN DẸP cuối script
    if ($baristaToken) {
        $null = Invoke-Api -Method "PUT" -Path "/store/status" -Token $baristaToken -Body @{ status = "OPEN" }
        $null = Invoke-Api -Method "PATCH" -Path "/menu/2/availability" -Token $baristaToken -Body @{ isAvailable = $true }
        if ($createdMenuId) {
            $null = Invoke-Api -Method "DELETE" -Path "/menu/$createdMenuId" -Token $baristaToken
        }
    }
}

Write-Host ""
Write-Host "=================================================="
Write-Host "  TONG KET E2E: $script:PassCount/$script:TotalCount PASS" -ForegroundColor Cyan
Write-Host "=================================================="

