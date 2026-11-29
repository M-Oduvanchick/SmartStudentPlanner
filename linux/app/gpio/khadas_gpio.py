"""Заготовка GPIO-слоя для реального устройства Khadas.

В учебной версии демонстрация идёт на Linux VM через VirtualGPIO.
Этот класс оставлен как точка расширения: на реальной плате здесь
будет работа с /dev/gpiochip*, libgpiod или аналогом.
"""


class KhadasGPIO:
    def __init__(self, pin_count: int = 4):
        self._pin_count = pin_count
        # TODO: инициализация реальных пинов Khadas (libgpiod / sysfs)
        print(f"[KhadasGPIO] Заготовка под Khadas, пинов: {pin_count}")

    def set_pin(self, pin: int, value: bool) -> None:
        raise NotImplementedError(
            "KhadasGPIO не реализован в учебной версии; используйте VirtualGPIO"
        )

    def cleanup(self) -> None:
        pass
