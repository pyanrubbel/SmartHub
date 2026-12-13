#include <TFT_eSPI.h>

namespace {

constexpr uint16_t COLOR_BACKGROUND = 0x0841;
constexpr uint16_t COLOR_PANEL = 0x10A2;
constexpr uint16_t COLOR_ACCENT = 0x07FF;
constexpr uint16_t COLOR_MUTED = 0xBDF7;
constexpr uint16_t COLOR_WARNING = 0xFD20;

enum class Page : uint8_t {
  Navigation = 1,
  Status = 2,
  Media = 3
};

TFT_eSPI tft;
Page currentPage = Page::Navigation;

void drawHeader(const char* title) {
  tft.fillRect(0, 0, 480, 38, COLOR_PANEL);
  tft.setTextDatum(TL_DATUM);
  tft.setTextColor(TFT_WHITE, COLOR_PANEL);
  tft.drawString(title, 14, 11, 2);
  tft.setTextDatum(TR_DATUM);
  tft.setTextColor(COLOR_ACCENT, COLOR_PANEL);
  tft.drawString("BLE: OFFLINE", 466, 11, 2);
}

void drawFooter() {
  tft.fillRect(0, 286, 480, 34, COLOR_PANEL);
  tft.setTextDatum(TL_DATUM);
  tft.setTextColor(COLOR_MUTED, COLOR_PANEL);
  tft.drawString("Preview via Serial: 1 MAP  2 STATUS  3 MEDIA", 12, 296, 2);
}

void drawNavigationPage() {
  drawHeader("NAVIGASI");

  tft.fillRoundRect(14, 50, 452, 91, 8, COLOR_PANEL);
  tft.setTextDatum(TL_DATUM);
  tft.setTextColor(COLOR_ACCENT, COLOR_PANEL);
  tft.drawString("BELOK KIRI", 28, 62, 4);
  tft.setTextColor(TFT_WHITE, COLOR_PANEL);
  tft.drawString("Jalan Contoh", 29, 103, 2);
  tft.setTextDatum(TR_DATUM);
  tft.setTextColor(TFT_WHITE, COLOR_PANEL);
  tft.drawString("120 m", 450, 76, 4);

  tft.fillRoundRect(14, 151, 283, 122, 8, COLOR_PANEL);
  tft.setTextDatum(TL_DATUM);
  tft.setTextColor(COLOR_MUTED, COLOR_PANEL);
  tft.drawString("PREVIEW RUTE", 26, 160, 2);
  tft.drawLine(157, 184, 157, 210, COLOR_ACCENT);
  tft.drawLine(157, 210, 221, 210, COLOR_ACCENT);
  tft.drawLine(221, 210, 221, 245, COLOR_ACCENT);
  tft.fillCircle(157, 184, 5, TFT_GREEN);
  tft.fillCircle(221, 245, 5, COLOR_WARNING);
  tft.fillTriangle(213, 215, 229, 215, 221, 204, COLOR_ACCENT);

  tft.fillRoundRect(307, 151, 159, 122, 8, COLOR_PANEL);
  tft.setTextDatum(TL_DATUM);
  tft.setTextColor(COLOR_MUTED, COLOR_PANEL);
  tft.drawString("TUJUAN", 320, 164, 2);
  tft.setTextColor(TFT_WHITE, COLOR_PANEL);
  tft.drawString("Demo", 320, 190, 4);
  tft.setTextColor(COLOR_ACCENT, COLOR_PANEL);
  tft.drawString("1.8 km", 320, 235, 2);

  drawFooter();
}

void drawStatusPage() {
  drawHeader("STATUS");

  const int16_t cardWidth = 219;
  const int16_t cardHeight = 99;
  const int16_t leftX = 14;
  const int16_t rightX = 247;
  const int16_t topY = 51;
  const int16_t bottomY = 162;

  tft.fillRoundRect(leftX, topY, cardWidth, cardHeight, 8, COLOR_PANEL);
  tft.fillRoundRect(rightX, topY, cardWidth, cardHeight, 8, COLOR_PANEL);
  tft.fillRoundRect(leftX, bottomY, cardWidth, cardHeight, 8, COLOR_PANEL);
  tft.fillRoundRect(rightX, bottomY, cardWidth, cardHeight, 8, COLOR_PANEL);

  tft.setTextDatum(TL_DATUM);
  tft.setTextColor(COLOR_ACCENT, COLOR_PANEL);
  tft.drawString("PONSEL", leftX + 13, topY + 12, 2);
  tft.drawString("JARINGAN", rightX + 13, topY + 12, 2);
  tft.drawString("MOTOR", leftX + 13, bottomY + 12, 2);
  tft.drawString("CUACA", rightX + 13, bottomY + 12, 2);
  tft.setTextColor(COLOR_MUTED, COLOR_PANEL);
  tft.drawString("Menunggu data BLE", leftX + 13, topY + 48, 2);
  tft.drawString("Belum tersedia", rightX + 13, topY + 48, 2);
  tft.drawString("Belum terhubung", leftX + 13, bottomY + 48, 2);
  tft.drawString("Belum tersedia", rightX + 13, bottomY + 48, 2);

  drawFooter();
}

void drawMediaPage() {
  drawHeader("MEDIA");

  tft.fillRoundRect(14, 51, 452, 222, 8, COLOR_PANEL);
  tft.setTextDatum(MC_DATUM);
  tft.setTextColor(COLOR_ACCENT, COLOR_PANEL);
  tft.drawString("SEDANG DIPUTAR", 240, 83, 2);
  tft.setTextColor(TFT_WHITE, COLOR_PANEL);
  tft.drawCentreString("Lagu Contoh", 240, 111, 4);
  tft.setTextColor(COLOR_MUTED, COLOR_PANEL);
  tft.drawCentreString("Artis Contoh", 240, 151, 2);

  tft.drawRoundRect(48, 188, 384, 8, 4, COLOR_MUTED);
  tft.fillRoundRect(48, 188, 118, 8, 4, COLOR_ACCENT);
  tft.fillTriangle(213, 222, 213, 246, 232, 234, TFT_WHITE);
  tft.fillRect(242, 222, 7, 24, TFT_WHITE);
  tft.fillRect(254, 222, 7, 24, TFT_WHITE);
  tft.setTextColor(COLOR_MUTED, COLOR_PANEL);
  tft.drawCentreString("Lirik: belum tersedia", 240, 264, 2);

  drawFooter();
}

void drawCurrentPage() {
  tft.fillScreen(COLOR_BACKGROUND);
  switch (currentPage) {
    case Page::Navigation:
      drawNavigationPage();
      break;
    case Page::Status:
      drawStatusPage();
      break;
    case Page::Media:
      drawMediaPage();
      break;
  }
}

void handleSerialPagePreview() {
  while (Serial.available() > 0) {
    const char command = static_cast<char>(Serial.read());
    if (command >= '1' && command <= '3') {
      currentPage = static_cast<Page>(command - '0');
      drawCurrentPage();
    }
  }
}

}  // namespace

void setup() {
  Serial.begin(115200);
  tft.init();
  tft.setRotation(1);
  drawCurrentPage();
  Serial.println("SmartHub TFT UI skeleton ready; press 1, 2, or 3 to preview pages.");
}

void loop() {
  handleSerialPagePreview();
  delay(10);
}
