import json, datetime, random

random.seed(7)

def ms(y, mo, d, h, mi):
    dt = datetime.datetime(y, mo, d, h, mi, tzinfo=datetime.timezone(datetime.timedelta(hours=8)))
    return int(dt.timestamp() * 1000)

def fuel(vid, rid, y, mo, d, odo, vol, price, disc, grade, station):
    disp = round(vol * price, 2)
    return {
        "id": rid, "vehicleId": vid, "kind": "FUEL", "time": ms(y, mo, d, 8, 20),
        "odometer": float(odo), "unitPrice": price, "volume": vol,
        "displayAmount": disp, "actualAmount": round(disp - disc, 2),
        "isFull": True, "isLowWarning": True, "grade": grade,
        "station": station, "prevRecorded": True, "note": "",
    }

def elec(vid, rid, y, mo, d, odo, kwh, price, station, full=True):
    disp = round(kwh * price, 2)
    return {
        "id": rid, "vehicleId": vid, "kind": "ELECTRIC", "time": ms(y, mo, d, 19, 40),
        "odometer": float(odo), "unitPrice": price, "volume": kwh,
        "displayAmount": disp, "actualAmount": disp,
        "isFull": full, "isLowWarning": False, "grade": "电",
        "station": station, "prevRecorded": True, "note": "",
    }

vehicles = [
    {"id": "v1", "name": "我的车", "plate": "京A·12345", "type": "GASOLINE", "createdAt": ms(2026, 3, 1, 0, 0)},
    {"id": "v2", "name": "家里的电车", "plate": "京B·88888", "type": "EV", "createdAt": ms(2026, 9, 10, 0, 0)},
    {"id": "v3", "name": "混动那台", "plate": "京C·66666", "type": "HYBRID", "createdAt": ms(2026, 8, 20, 0, 0)},
]

energy = []

# v1：9 次加满，每 25 天一次，从 5 月 12 日到 12 月 12 日
base = datetime.date(2026, 5, 12)
for i in range(9):
    d = base + datetime.timedelta(days=25 * i)
    vol = round(42 + random.uniform(0, 4), 2)
    price = round(7.78 + random.uniform(0, 0.22), 2)
    energy.append(fuel("v1", f"e1-{i}", d.year, d.month, d.day,
                       10000 + i * 560, vol, price, round(random.uniform(8, 22), 2),
                       "95#", ["中石化", "中石油", "壳牌"][i % 3]))

# v2：纯电，6 次充满
base = datetime.date(2026, 9, 15)
for i in range(6):
    d = base + datetime.timedelta(days=16 * i)
    energy.append(elec("v2", f"e2-{i}", d.year, d.month, d.day,
                       20000 + i * 385, round(28 + random.uniform(0, 4), 2),
                       round(1.12 + random.uniform(0, 0.2), 2),
                       ["家用桩", "特来电", "国家电网"][i % 3]))

# v3：混动，油电交替
base = datetime.date(2026, 9, 1)
for i in range(6):
    d = base + datetime.timedelta(days=18 * i)
    if i % 2 == 0:
        energy.append(fuel("v3", f"e3-{i}", d.year, d.month, d.day,
                           30000 + i * 520, round(38 + random.uniform(0, 3), 2),
                           round(7.85 + random.uniform(0, 0.15), 2), round(random.uniform(5, 15), 2),
                           "92#", "中石化"))
    else:
        energy.append(elec("v3", f"e3-{i}", d.year, d.month, d.day,
                           30000 + i * 520, round(18 + random.uniform(0, 4), 2), 1.2, "家用桩"))

expenses = [
    {"id": "x1", "vehicleId": "v1", "time": ms(2026, 6, 18, 10, 0), "category": "保险", "amount": 2850.0, "note": "交强+商业"},
    {"id": "x2", "vehicleId": "v1", "time": ms(2026, 8, 9, 15, 30), "category": "维修保养", "amount": 580.0, "note": "小保养 机油机滤"},
    {"id": "x3", "vehicleId": "v1", "time": ms(2026, 8, 22, 9, 0), "category": "高速费", "amount": 185.0, "note": "京港澳往返"},
    {"id": "x4", "vehicleId": "v1", "time": ms(2026, 10, 3, 11, 0), "category": "交通罚款", "amount": 200.0, "note": "压实线"},
    {"id": "x5", "vehicleId": "v1", "time": ms(2026, 10, 3, 18, 0), "category": "高速费", "amount": 96.0, "note": ""},
    {"id": "x6", "vehicleId": "v1", "time": ms(2026, 11, 20, 16, 0), "category": "其他", "amount": 128.0, "note": "洗车+玻璃水"},
    {"id": "x7", "vehicleId": "v1", "time": ms(2026, 12, 6, 14, 0), "category": "维修保养", "amount": 340.0, "note": "换雨刮"},
    {"id": "x8", "vehicleId": "v2", "time": ms(2026, 11, 2, 10, 0), "category": "保险", "amount": 4200.0, "note": ""},
    {"id": "x9", "vehicleId": "v3", "time": ms(2026, 10, 15, 10, 0), "category": "高速费", "amount": 120.0, "note": ""},
]

data = {"vehicles": vehicles, "energyRecords": energy, "expenses": expenses}
with open("test-data.json", "w", encoding="utf-8") as f:
    json.dump(data, f, ensure_ascii=False, indent=2)

# --- 自检：按与 Kotlin 相同的口径核算 v1 ---
v1 = [r for r in energy if r["vehicleId"] == "v1"]
v1.sort(key=lambda r: (r["odometer"], r["time"]))
seg_km = 0.0
seg_fuel = 0.0
for i in range(1, len(v1)):
    seg_km += v1[i]["odometer"] - v1[i - 1]["odometer"]
    seg_fuel += v1[i]["volume"]
print("v1 记录数:", len(v1))
print("v1 区间总里程: %.0f km" % seg_km)
print("v1 区间总油量: %.2f L" % seg_fuel)
print("v1 平均油耗: %.2f L/100km" % (seg_fuel / seg_km * 100))
print("v1 最新一箱油耗: %.2f L/100km" % (v1[-1]["volume"] / (v1[-1]["odometer"] - v1[-2]["odometer"]) * 100))
tot = sum(r["actualAmount"] for r in v1) + sum(e["amount"] for e in expenses if e["vehicleId"] == "v1")
print("v1 总支出: %.2f" % tot)
print("v1 油费: %.2f" % sum(r["actualAmount"] for r in v1))
print("v1 其他支出: %.2f" % sum(e["amount"] for e in expenses if e["vehicleId"] == "v1"))
