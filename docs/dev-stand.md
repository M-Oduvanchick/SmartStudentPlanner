# Локальный dev-стенд

Стенд рассчитан на Windows 11 с Android-эмулятором и Linux VM в VirtualBox.
В VM Docker Compose запускает PostgreSQL, backend, `schedule-refresh` и
демонстрационный источник XLSX. Linux-клиент запускается однократно и пишет в
терминал результаты REST-запросов и `VirtualGPIO`. Для репетиции можно поднять
тот же Compose на Windows через Docker Desktop.

## Интеграция и GitHub Actions

1. Соберите ветку `dev` из `task/backend`, `task/android` и `task/linux` по
   принятому в команде процессу. Итоговый checkout должен содержать `backend/`,
   `SmartStudentPlanner_Android/` и `linux/`. Используйте общий `compose.yaml`.
   Старый `docker-compose.yml` из Linux-ветки использует соседний checkout,
   поэтому на стенде всегда указывайте общий файл явно.
2. Workflow `CI/CD dev` проверяет PR в `dev` и `main` на GitHub-hosted runner.
   В промежуточном PR без Android или Linux соответствующая задача пропускается.
   Для публикации из `dev` нужны все три компонента и зелёные проверки.
3. На `push` в `dev` workflow публикует backend и Linux в GHCR с полным SHA
   коммита в теге. Из того же коммита сохраняется артефакт `android-debug-<SHA>`.
   Задача `verify-published` скачивает опубликованные образы, поднимает временный
   стек с чистой PostgreSQL и проверяет API, Linux-клиент и автопроверку. Для
   демонстрации берите SHA запуска с успешным `verify-published`.

В публичном репозитории используйте GitHub-hosted runners. Проверить, что
задание `verify-published` выполнено, можно на вкладке **Actions**. Если GHCR
пакеты приватные, войдите в реестр в VM с правом чтения. В GitHub Actions
публикация использует встроенный `GITHUB_TOKEN` с правом `packages: write`.
См. [рекомендации GitHub по раннерам](https://docs.github.com/en/actions/how-tos/manage-runners/self-hosted-runners/add-runners)
и [публикацию контейнеров](https://docs.github.com/en/actions/tutorials/publish-packages/publish-docker-images).

### Автоматическая доставка в VM из приватного репозитория

Для этого варианта используйте отдельный приватный репозиторий с тем же кодом
и веткой `dev`. Создайте GitHub Environment `dev`, ограничьте его веткой `dev`
и установите секрет `PLANNER_DEV_JWT_SECRET_KEY` длиной от 32 символов.
В **Settings → Actions → Runners** зарегистрируйте Linux x64 runner внутри
выделенной Linux VM с дополнительной меткой `planner-dev`. Используйте команды
и временный токен, которые покажет GitHub. У пользователя раннера должны
работать `git`, `docker info` и `docker compose version`. После проверки
задайте repository variable `ENABLE_DEV_VM_DEPLOY=true`. На следующем успешном
`push` в `dev` задача `deploy-vm` обновит стенд из готовых образов. [Регистрация self-hosted runner](https://docs.github.com/en/actions/how-tos/manage-runners/self-hosted-runners/add-runners)

## Первый запуск на ПК

1. В VirtualBox настройте NAT port forwarding `127.0.0.1:8000` (Windows) →
   `8000/tcp` (Linux VM). Для проброса API должен слушать сетевой интерфейс VM.
   В корневом `.env` внутри VM задайте `PLANNER_API_BIND=0.0.0.0`. При запуске
   прямо через Docker Desktop оставьте стандартный bind `127.0.0.1` и отключите
   проброс на том же порту, если запущена VM. PostgreSQL остаётся внутри Docker.
   [NAT в VirtualBox](https://docs.oracle.com/en/virtualization/virtualbox/7.2/user/networkingdetails.html)
2. Для ручного запуска в корневом `.env` также задайте случайный
   `JWT_SECRET_KEY` длиной от 32 символов и
   `SCHEDULE_REFRESH_INTERVAL_SECONDS=15`. Значение JWT сохраните в VM и не
   передавайте в чат. Docker Compose загружает `.env` из корня проекта.
3. В Linux VM откройте checkout проверенного SHA. Выполните команды из корня.

   ```bash
   sha=$(git rev-parse HEAD)
   bash deploy/run-dev.sh "$sha"
   bash deploy/run-dev.sh "$sha" ps
   curl -fsS http://127.0.0.1:8000/health
   ```

   Скрипт проверяет, что checkout совпадает с SHA, скачивает образы и ждёт
   готовности сервисов. Для приватной копии задайте переменную
   `PLANNER_IMAGE_REPOSITORY=ghcr.io/<owner>/<repository>` в окружении shell.
   Имя должно быть в нижнем регистре. Автоматический workflow задаёт его сам.
4. На Windows проверьте тот же `/health`. Установите APK из артефакта на
   эмулятор. APK собирается с `http://10.0.2.2:8000/`, где `10.0.2.2` ведёт
   на `127.0.0.1` Windows. [Сеть Android Emulator](https://developer.android.com/studio/run/emulator-networking-address)

Для сборки без GHCR в VM или Docker Desktop выполните из корня

```bash
docker compose -p smart-student-dev -f compose.yaml -f deploy/compose.demo.yaml --profile demo build backend linux
docker compose -p smart-student-dev -f compose.yaml -f deploy/compose.demo.yaml up -d --no-build --wait
```

В этом режиме в командах ниже вместо `bash deploy/run-dev.sh "$sha"`
используйте `docker compose -p smart-student-dev -f compose.yaml -f deploy/compose.demo.yaml`.
Запускайте только выбранный стенд на порту 8000.

## Сценарии демонстрации

### Android → backend → Linux

1. В Android зарегистрируйте новый демонстрационный аккаунт и войдите.
2. Выберите группу `ИВТ-25-1б` и найденный файл `До смены`. Покажите занятие
   «БАЗЫ ДАННЫХ» с временем и аудиторией. Создайте две задачи и одно ДЗ с
   будущими сроками, отметьте одну задачу выполненной.
3. Перезапустите Android-приложение. Проверьте расписание, статус задачи и ДЗ.
4. В терминале VM передайте логин этого аккаунта и введите его пароль скрыто.

   ```bash
   read -r -p 'Логин демо-аккаунта: ' PLANNER_LOGIN
   read -r -s -p 'Пароль: ' PLANNER_PASSWORD; printf '\n'
   export PLANNER_LOGIN PLANNER_PASSWORD
   bash deploy/run-dev.sh "$sha" run --rm -T -e PLANNER_LOGIN -e PLANNER_PASSWORD linux
   unset PLANNER_LOGIN PLANNER_PASSWORD
   ```

   Ожидаются одна активная задача, ближайшее занятие, ближайший дедлайн и
   строки `VirtualGPIO`. Для воспроизводимости демонстрационный XLSX содержит
   занятие на каждый день недели.

### Автопроверка и ошибка источника

Для уже выбранной группы переключите версию файла внутри контейнера источника.

```bash
bash deploy/run-dev.sh "$sha" exec -T schedule-source python /demo/schedule_source.py changed
```

Дождитесь одного прохода автопроверки и заново откройте расписание в Android
или запросите его через REST. Должна появиться «ДИСКРЕТНАЯ МАТЕМАТИКА» без
ручного обновления из Excel. Затем выполните

```bash
bash deploy/run-dev.sh "$sha" exec -T schedule-source python /demo/schedule_source.py unavailable
bash deploy/run-dev.sh "$sha" logs -f schedule-refresh
```

После `Cannot refresh PNRPU schedule file` проверьте, что новое расписание
по-прежнему доступно. Завершите просмотр логов через `Ctrl+C` и верните источник
в режим `original` той же командой `exec`. Следующий проход вернёт исходный
предмет. Автоматический аналог сценария для отдельной проверки в VM

```bash
python3 deploy/smoke.py --release-sha "$sha" --check-refresh
```

Команда создаёт новый тестовый аккаунт, меняет режим источника и возвращает
его в `original` после прогона. Запускайте её перед демонстрацией. Требуется
Python 3.11+ и заведомо работающий интервал автопроверки меньше 60 секунд.

## Остановка и откат

Для остановки используйте `bash deploy/run-dev.sh "$sha" stop`.
Для обновления повторите развёртывание с новым проверенным SHA. Для отката
верните checkout и образы предыдущего проверенного SHA. Если новая миграция
несовместима с предыдущим backend, используйте согласованный план восстановления
с резервной копией PostgreSQL. Volume с данными сохраняется при обычной
остановке и обновлении.
