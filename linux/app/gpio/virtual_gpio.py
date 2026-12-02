"""Имитация GPIO для демонстрации на Linux VM.

На реальной Khadas используется KhadasGPIO (см. khadas_gpio.py).
VirtualGPIO просто пишет состояние пинов в консоль, чтобы сценарий
"Linux-устройство индицирует события" можно было показать без железа.
"""


class VirtualGPIO:
    """Программная замена GPIO: состояние пинов хранится в памяти."""

    def __init__(self, pin_count: int = 4):
        self._pins = {pin: False for pin in range(pin_count)}
        print(f"[VirtualGPIO] Инициализировано пинов: {pin_count}")

    def set_pin(self, pin: int, value: bool) -> None:
        if pin not in self._pins:
            raise ValueError(f"Неизвестный пин: {pin}")
        self._pins[pin] = bool(value)
        state = "ON" if value else "OFF"
        print(f"[VirtualGPIO] Пин {pin} -> {state}")

    def get_pin(self, pin: int) -> bool:
        return self._pins[pin]

    def cleanup(self) -> None:
        for pin in self._pins:
            self._pins[pin] = False
        print("[VirtualGPIO] Все пины сброшены")
