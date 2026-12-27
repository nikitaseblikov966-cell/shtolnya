# Shtolnya Helper (Fabric, Minecraft 1.16.5)

## Сборка
JDK 17 и Gradle 7.6: `gradle build`, затем берите jar из build/libs (не -sources).
Без установки: залейте проект в репозиторий GitHub, вкладка Actions соберёт jar.

## Установка
Fabric Loader для 1.16.5, в папку mods: этот jar и Fabric API 0.42.0+1.16.

## Клавиши (меняются в настройках управления)
Правый Shift — меню, B — метка, N — отправить метку в чат, G — Inventory Bind,
V — таймер стана, левый Alt (держать) — FreeLook.

## config/shtolnya.json
bindItem, stunSeconds, stunTrigger (фраза из чата сервера), protectedName,
hints: item (часть названия), text, radius, price. Править при закрытой игре.

## Правила сервера
Перед игрой проверьте правила HolyWorld: FreeLook, No Fog, Brightness,
TNT Radar и Inventory Bind могут быть запрещены и привести к бану.
