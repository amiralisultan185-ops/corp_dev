from pathlib import Path
from html import escape
import json

from PIL import Image
from reportlab.pdfbase import pdfmetrics
from reportlab.pdfbase.ttfonts import TTFont
from reportlab.lib import colors
from reportlab.lib.enums import TA_CENTER, TA_LEFT
from reportlab.lib.pagesizes import A4
from reportlab.lib.styles import ParagraphStyle, getSampleStyleSheet
from reportlab.platypus import (
    SimpleDocTemplate, Paragraph, Spacer, Table, TableStyle,
    PageBreak, Flowable, KeepTogether,
)


ROOT = Path(__file__).resolve().parent
SCREENSHOTS = ROOT / 'screenshots'
OUTPUT = ROOT / 'Lab7_Traffic_Inspection_Sultan_Amirali_RU.pdf'
FONT_DIR = Path('C:/Windows/Fonts')
pdfmetrics.registerFont(TTFont('ArialLab', str(FONT_DIR / 'arial.ttf')))
pdfmetrics.registerFont(TTFont('ArialLabBold', str(FONT_DIR / 'arialbd.ttf')))
pdfmetrics.registerFont(TTFont('ConsolasLab', str(FONT_DIR / 'consola.ttf')))
pdfmetrics.registerFontFamily('ArialLab', normal='ArialLab', bold='ArialLabBold')

PAGE_W, PAGE_H = A4
MARGIN = 49
WIDTH = PAGE_W - 2 * MARGIN
STYLES = {
    'title': ParagraphStyle('LabTitle', fontName='ArialLabBold', fontSize=19, leading=23,
                            spaceAfter=7, textColor=colors.black),
    'subtitle': ParagraphStyle('LabSubtitle', fontName='ArialLabBold', fontSize=14,
                               leading=18, spaceAfter=10, textColor=colors.black),
    'h1': ParagraphStyle('LabH1', fontName='ArialLabBold', fontSize=13.5, leading=17,
                         spaceBefore=9, spaceAfter=9, textColor=colors.black,
                         keepWithNext=True),
    'h2': ParagraphStyle('LabH2', fontName='ArialLabBold', fontSize=11.5, leading=15,
                         spaceBefore=9, spaceAfter=5, textColor=colors.black,
                         keepWithNext=True),
    'body': ParagraphStyle('LabBody', fontName='ArialLab', fontSize=10.5, leading=14.4,
                           spaceAfter=7, textColor=colors.black),
    'meta': ParagraphStyle('LabMeta', fontName='ArialLab', fontSize=10, leading=14,
                           spaceAfter=5, textColor=colors.black),
    'caption': ParagraphStyle('LabCaption', fontName='ArialLab', fontSize=9, leading=12,
                              spaceBefore=4, spaceAfter=9, textColor=colors.HexColor('#333333')),
    'cell': ParagraphStyle('LabCell', fontName='ArialLab', fontSize=10, leading=13,
                           spaceAfter=0, textColor=colors.black),
    'headcell': ParagraphStyle('LabHeadCell', fontName='ArialLabBold', fontSize=10,
                               leading=13, spaceAfter=0, textColor=colors.black),
    'source': ParagraphStyle('LabSource', fontName='ArialLab', fontSize=9, leading=12.4,
                             spaceAfter=5, textColor=colors.black),
    'code': ParagraphStyle('LabCode', fontName='ConsolasLab', fontSize=9.2,
                           leading=13.5, spaceAfter=8, textColor=colors.black),
}


class ScreenshotViewport(Flowable):
    """Clip an original screenshot at PDF layout time without changing its pixels."""

    def __init__(self, filename, crop=None, width=WIDTH):
        Flowable.__init__(self)
        self.filename = str(SCREENSHOTS / filename)
        self.image_width, self.image_height = Image.open(self.filename).size
        self.crop = crop or (0, 0, self.image_width, self.image_height)
        left, top, right, bottom = self.crop
        assert 0 <= left < right <= self.image_width
        assert 0 <= top < bottom <= self.image_height
        self.width = width
        self.height = width * (bottom - top) / (right - left)
        self.hAlign = 'CENTER'

    def draw(self):
        left, top, right, bottom = self.crop
        scale = self.width / (right - left)
        c = self.canv
        c.saveState()
        clip = c.beginPath()
        clip.rect(0, 0, self.width, self.height)
        c.clipPath(clip, stroke=0, fill=0)
        c.drawImage(self.filename, -left * scale,
                    -(self.image_height - bottom) * scale,
                    width=self.image_width * scale,
                    height=self.image_height * scale, mask='auto')
        c.restoreState()


story = []


def p(text, style='body'):
    story.append(Paragraph(text, STYLES[style]))


def q(question, answer):
    p(f'<b>{question}</b> {answer}')


def figure(filename, caption, crop=None, width=WIDTH):
    story.append(KeepTogether([
        ScreenshotViewport(filename, crop, width),
        Paragraph(caption, STYLES['caption']),
    ]))


def table(headers, rows, widths):
    cells = [[Paragraph(escape(h), STYLES['headcell']) for h in headers]]
    for row in rows:
        cells.append([Paragraph(escape(str(v)), STYLES['cell']) for v in row])
    t = Table(cells, colWidths=widths, repeatRows=1, hAlign='LEFT')
    commands = [
        ('BACKGROUND', (0, 0), (-1, 0), colors.HexColor('#E8EDF2')),
        ('GRID', (0, 0), (-1, -1), 0.55, colors.HexColor('#D9D9D9')),
        ('VALIGN', (0, 0), (-1, -1), 'MIDDLE'),
        ('LEFTPADDING', (0, 0), (-1, -1), 8),
        ('RIGHTPADDING', (0, 0), (-1, -1), 8),
        ('TOPPADDING', (0, 0), (-1, -1), 4.5),
        ('BOTTOMPADDING', (0, 0), (-1, -1), 4.5),
    ]
    t.setStyle(TableStyle(commands))
    story.append(t)
    story.append(Spacer(1, 10))


# Page 1
p('Лабораторная работа 7', 'title')
p('Исследование трафика в Reqable', 'subtitle')
p('Курс Mobile and Web Application Security', 'meta')
p('Автор Sultan Amirali<br/>Дата 24 ноября 2026 года', 'meta')
p('Я перехватил запросы браузера к httpbin.org, исследовал ответы сервера и '
  'передал параметр в URL. HTTP и HTTPS вернули код 200; HTTPS обеспечивает '
  'защиту данных при передаче, а обычный HTTP передаёт их без TLS.')
p('<b>Цель работы.</b> Научиться читать HTTP-запросы и ответы, различать HTTP '
  'и HTTPS и определять потенциальные риски передачи данных.')
p('<b>Среда.</b> Windows, Reqable Desktop и Chrome. Использован предусмотренный '
  'заданием вариант с настольным браузером и учебным сайтом httpbin.org.')
p('Задание 1 Интерфейс Reqable', 'h1')
figure('01_reqable_interface.png',
       'Рисунок 1. Главное окно Reqable до начала захвата. Вкладка «Трафик» пуста, '
       'кнопка «Запись» находится справа сверху.', width=410)
q('Что такое прокси?',
  'Это посредник между клиентом и сервером. В опыте браузер направлял запросы '
  'через Reqable, где можно было исследовать их содержимое.')
q('Что видно в списке трафика?',
  'ID, HTTP-метод, URL и приложение-источник. При выборе записи открываются '
  'сведения о запросе и ответе, включая код состояния, заголовки и тело.')
q('Чем запрос отличается от ответа?',
  'Запрос отправляет клиент, чтобы получить данные или выполнить действие. '
  'Ответ отправляет сервер с результатом обработки и кодом состояния.')
story.append(PageBreak())

# Page 2
p('Задание 2 Первый захваченный запрос', 'h1')
p('В Chrome я открыл https://httpbin.org/get и выбрал соответствующую запись '
  'ID 11 в Reqable. Результаты сведены в таблицу.')
table(['Показатель', 'Наблюдение'], [
    ('Request URL', 'https://httpbin.org/get'),
    ('HTTP method', 'GET'),
    ('Response status code', '200'),
    ('Content type ответа', 'application/json'),
    ('Один заголовок запроса', 'sec-ch-ua-platform: "Windows"'),
], [WIDTH * .42, WIDTH * .58])
figure('03_get_status_200_json_type.png',
       'Рисунок 2. Фрагмент ответа на GET /get. Видны HTTP/2 200 и заголовок '
       'content-type: application/json.', crop=(705, 620, 1310, 800), width=410)
figure('04_get_request_headers_response_json.png',
       'Рисунок 3. Вверху показаны заголовки запроса, включая sec-ch-ua-platform; '
       'внизу начинается JSON-ответ с пустым объектом args.',
       crop=(995, 285, 1905, 765), width=390)
q('Что означает GET?',
  'Это метод получения представления ресурса. В данном опыте браузер '
  'запросил данные и отправил запрос без тела.')
q('Что сообщает код состояния?',
  'Код 200 означает успешную обработку запроса. Он описывает результат '
  'обработки, а не безопасность соединения.')
q('Что вернул сервер?',
  'JSON с информацией о запросе: на скриншоте видны args и headers. '
  'Объект args пуст, поскольку URL /get не содержал параметров. '
  'Заголовок sec-ch-ua-platform сообщает платформу браузера.')
story.append(PageBreak())

# Page 3
p('Задание 3 Сравнение HTTP и HTTPS', 'h1')
p('Я последовательно открыл /headers по HTTPS и HTTP. Оба запроса получили '
  'ответ 200. Выбранный HTTP-запрос вернул данные без перенаправления.')
table(['Характеристика', 'HTTPS', 'HTTP'], [
    ('Начало URL', 'https://', 'http://'),
    ('Версия в опыте', 'HTTP/2 (h2)', 'HTTP/1.1'),
    ('Удалённый порт', '443', '80'),
    ('Код ответа', '200', '200'),
    ('Шифрование через TLS', 'Есть', 'Нет'),
], [WIDTH * .40, WIDTH * .30, WIDTH * .30])
figure('05_https_headers_status_200.png',
       'Рисунок 4. Сводка HTTPS-запроса /headers, ID 349: h2, код 200, порт 443.',
       crop=(995, 255, 1905, 465), width=445)
figure('06_http_headers_status_200.png',
       'Рисунок 5. Сводка HTTP-запроса /headers, ID 378: HTTP/1.1, код 200, порт 80.',
       crop=(995, 255, 1905, 465), width=445)
q('Какое соединение использует шифрование?',
  'HTTPS использует TLS. Обычный HTTP не обеспечивает шифрование передаваемых '
  'заголовков и тела сообщения.')
q('Какую защиту даёт HTTPS?',
  'Он защищает конфиденциальность и целостность данных в пути, а корректная '
  'проверка сертификата позволяет удостовериться в подлинности сервера.')
q('Гарантирует ли HTTPS безопасность самого сервера?',
  'Нет. На сервере могут оставаться уязвимости, а приложение может небезопасно '
  'хранить полученную информацию.')
p('<b>Уточнение.</b> Версия HTTP сама по себе не определяет наличие шифрования: '
  'HTTP/1.1 также может работать через HTTPS. В Reqable содержимое HTTPS видно '
  'потому, что браузер доверяет сертификату прокси; соединения браузер - Reqable '
  'и Reqable - сервер обрабатываются отдельно [2, 3].')
story.append(PageBreak())

# Page 4
p('Задание 4 Параметр URL и ответ сервера', 'h1')
p('В Chrome я открыл следующий адрес и выбрал запрос ID 408 в Reqable.')
p('https://httpbin.org/anything?course=mobile-security', 'code')
figure('07_query_course_response_args.png',
       'Рисунок 6. Полный URL содержит course=mobile-security. В JSON-ответе '
       'то же значение находится в объекте args; код ответа 200.',
       crop=(875, 215, 1905, 784), width=WIDTH)
table(['Элемент', 'Значение'], [
    ('Путь', '/anything'),
    ('Имя параметра', 'course'),
    ('Значение параметра', 'mobile-security'),
    ('Поле ответа', 'args.course'),
], [WIDTH * .42, WIDTH * .58])
q('Что такое параметр запроса?',
  'Это значение, передаваемое в строке запроса URL. После знака ? '
  'указана пара имя=значение: course=mobile-security.')
q('Где видно значение mobile-security?',
  'Оно видно в URL запроса и в JSON-ответе сервера: '
  'args содержит поле course со значением mobile-security. Это подтверждает '
  'получение параметра сервером.')
q('Почему чувствительные данные не следует передавать в URL?',
  'Путь и параметры могут сохраняться в истории браузера и журналах сервера '
  'или прокси. HTTPS шифрует их при сетевой передаче, но не предотвращает '
  'такое сохранение на конечных устройствах и доверенных посредниках.')
story.append(PageBreak())

# Page 5
p('Задание 5 Назначение Reqable', 'h1')
p('Для ответов выбран Reqable, который использовался в практической части.')
q('Что инструмент помогает увидеть специалисту по безопасности?',
  'Адреса серверов, методы GET и POST, URL, параметры, заголовки и тела '
  'запросов и ответов, а также коды состояния. Это помогает проследить, '
  'куда приложение отправляет информацию и какие данные получает.')
q('На каких устройствах работает Reqable?',
  'Есть настольные версии для Windows, macOS и Linux и мобильные версии '
  'для Android и iOS. В работе использована версия для Windows [1].')
q('Какую проблему безопасности можно исследовать?',
  'Например, передачу пароля или токена авторизации по обычному HTTP. '
  'Адрес назначения и содержимое запроса позволяют исследовать, '
  'куда и каким способом приложение отправляет чувствительные данные.')
q('Какая настройка нужна для просмотра HTTPS?',
  'Нужно направить трафик браузера через прокси Reqable, установить '
  'корневой сертификат Reqable в доверенное хранилище, используемое клиентом, '
  'и включить захват. Одного запуска программы и перехода по ссылке '
  'недостаточно, если прокси или доверие к сертификату не настроены [2, 3].')
p('Reqable помогает вручную исследовать обмен данными. Само наличие '
  'захваченного запроса не доказывает уязвимость; результаты требуют '
  'анализа. Просмотр трафика следует отличать от полноценного '
  'автоматического сканирования уязвимостей.')
p('Риск и рекомендация', 'h2')
p('<b>Потенциальный риск.</b> Если мобильное приложение передаёт токен по HTTP, '
  'участник, контролирующий сетевой путь, может прочитать или изменить трафик. '
  'В лабораторной проверялись учебные запросы; передача настоящих токенов '
  'и эксплуатация такого сценария не выполнялись.')
p('<b>Рекомендация.</b> Передавать чувствительные данные через HTTPS с '
  'корректной проверкой сертификатов и не помещать пароли и токены в URL.')
p('Вывод', 'h2')
p('Я исследовал запрос GET /get, сравнил ответы /headers по HTTP и HTTPS '
  'и проверил передачу параметра course в /anything. Все выбранные запросы '
  'получили код 200. Скриншоты подтверждают методы, URL, версии HTTP, '
  'заголовки и возвращённое сервером значение параметра.')
p('Источники', 'h2')
sources = [
    ('1', 'Reqable Introduction', 'https://reqable.com/en-US/docs/introduction/'),
    ('2', 'Reqable Tutorial API Debugging', 'https://reqable.com/en-US/docs/getting-started/tutorial-capture/'),
    ('3', 'Reqable Install Certificate', 'https://reqable.com/en-US/docs/getting-started/installation/'),
]
for num, label, url in sources:
    p(f'{num}. <link href="{url}" color="#000000"><u>{label}</u></link>. '
      'Официальная документация. Дата обращения 24.11.2026.', 'source')


def footer(canvas, doc):
    canvas.saveState()
    canvas.setFont('ArialLab', 8)
    canvas.setFillColor(colors.HexColor('#555555'))
    canvas.drawRightString(PAGE_W - MARGIN, 25, str(doc.page))
    canvas.restoreState()


doc = SimpleDocTemplate(str(OUTPUT), pagesize=A4, rightMargin=MARGIN,
                        leftMargin=MARGIN, topMargin=43, bottomMargin=40,
                        title='Лабораторная работа 7 Исследование трафика в Reqable',
                        author='Sultan Amirali', subject='Mobile and Web Application Security',
                        allowSplitting=1)
doc.build(story, onFirstPage=footer, onLaterPages=footer)
print(json.dumps({'pdf': str(OUTPUT), 'bytes': OUTPUT.stat().st_size}, ensure_ascii=False))
