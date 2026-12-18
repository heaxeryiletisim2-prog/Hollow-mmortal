# Hollow Immortal

Paper 1.21 – 1.21.11 için ölümsüzlük pluginı.

## Komut
`/immortal <oyuncu_adı>` — oyuncuyu ölümsüz yapar. Tekrar yazınca kaldırır. (İzin: `hollowimmortal.use`, varsayılan OP)

## Nasıl çalışır
- Ölümsüz oyuncu hasar alır, canı gider ama **yarım kalpten (1 can) aşağı inemez**.
- Elinde (sağ veya sol el fark etmez) **Ölümsüzlük Totemi** varken can yarım kalbin altına inecek olursa **totem patlar**.
- Totem yokken can yarım kalpte kalır.
- Can yarım kalpteyken oyuncuya **3 saniyelik Yenilenme I** verilir.
- Ölümsüz oyuncu listesi `plugins/HollowImmortal/data.yml` içinde saklanır (sunucu yeniden başlasa da kalır).
- Mesajlar ve efekt süreleri `config.yml` içinde.

## Derleme
GitHub'a yükle; **Actions → Build** çalışınca `HollowImmortal` artifact'ı içinde jar çıkar.
Yerelde: `mvn package` → `target/HollowImmortal-1.0.0.jar` → sunucunun `plugins/` klasörüne at.
Java 21 gerekir.
