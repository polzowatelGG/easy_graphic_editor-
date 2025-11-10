import java.awt.*;
import java.awt.event.*;
import java.awt.image.BufferedImage;
import java.awt.image.ColorModel;
import java.awt.image.WritableRaster;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Stack;
import javax.imageio.ImageIO;
import javax.swing.*;

public class risovashka {

    int width = 800;
    int height = 600;
    private int brushSize = 10;

    JFrame frame;
    JPanel drawingPanel;
    JPanel toolPanel;
    JPanel layersPanel;
    BufferedImage compositeImage;
    boolean loading = false;

    JButton cursorBtn;
    JButton brushBtn;
    JButton eraserBtn;
    JButton colorPickerBtn;
    JButton fillBtn;
    JButton shapeBtn;
    JButton undoBtn;

    Color currentColor = Color.BLACK;

    enum Tool {
        CURSOR, BRUSH, ERASER, FILL, SHAPE
    }
    private Tool currentTool = Tool.CURSOR;

    private int prevX = -1, prevY = -1;
    private int imageOffsetX = 0;
    private int imageOffsetY = 0;

    // Для undo
    Stack<BufferedImage> undoStack = new Stack<>();

    // Для рисования фигур
    enum ShapeType {
        RECTANGLE, OVAL
    }
    private ShapeType currentShape = ShapeType.RECTANGLE;

    private Point shapeStartPoint = null;
    private Point shapeEndPoint = null;

    // Работа со слоями
    private ArrayList<Layer> layers = new ArrayList<>();
    private int activeLayerIndex = 0;
    private JList<Layer> layersList;
    private DefaultListModel<Layer> layersListModel;

    class Layer {
        BufferedImage image;
        String name;
        boolean visible = true;

        public Layer(String name, int width, int height) {
            this.name = name;
            this.image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = this.image.createGraphics();
            g.setColor(new Color(0, 0, 0, 0)); // Прозрачный
            g.fillRect(0, 0, width, height);
            g.dispose();
        }

        @Override
        public String toString() {
            return name + (visible ? " (видимый)" : " (скрытый)");
        }
    }

    public risovashka() {
        frame = new JFrame("risoVashka");
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        frame.setSize(width + 300, height); // Увеличили ширину для панели слоев
        frame.setLocationRelativeTo(null);
        frame.setResizable(true);
        frame.getContentPane().setBackground(new Color(38, 38, 38));

        // Инициализация слоев
        layersListModel = new DefaultListModel<>();
        layersList = new JList<>(layersListModel);
        layersList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        layersList.setCellRenderer(new LayerListRenderer());
        layersList.addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting() && layersList.getSelectedIndex() != -1) {
                activeLayerIndex = layersList.getSelectedIndex();
            }
        });

        // Панель инструментов слева
        setupToolPanel();

        // Панель слоев справа
        setupLayersPanel();

        // Центральная панель рисования
        setupDrawingPanel();

        // Меню
        createMenu();

        // Создаем первый слой по умолчанию
        addNewLayer("Слой 1");

        frame.setVisible(true);
    }

    private void setupToolPanel() {
        toolPanel = new JPanel();
        toolPanel.setLayout(new BoxLayout(toolPanel, BoxLayout.Y_AXIS));
        toolPanel.setBackground(new Color(38, 38, 38));
        toolPanel.setPreferredSize(new Dimension(100, height));

        JSlider brushSizeSlider = new JSlider(1, 50, brushSize);
        brushSizeSlider.setMajorTickSpacing(10);
        brushSizeSlider.setPaintTicks(true);
        brushSizeSlider.setPaintLabels(true);
        brushSizeSlider.setToolTipText("Размер");

        brushSizeSlider.addChangeListener(e -> {
            brushSize = brushSizeSlider.getValue();
            System.out.println("Размер: " + brushSize);
        });

        toolPanel.add(Box.createVerticalStrut(10));
        JLabel sizeLabel = new JLabel("Размер", SwingConstants.CENTER);
        sizeLabel.setForeground(Color.WHITE);
        toolPanel.add(sizeLabel);
        toolPanel.add(brushSizeSlider);

        // Загрузка иконок
        try {
            String iconsPath = System.getProperty("user.home") + "/Desktop/иб-124/ЯП/экзамен/resources/";
            
            BufferedImage cursorIcon = ImageIO.read(new File(iconsPath + "cursor.png"));
            BufferedImage brushIcon = ImageIO.read(new File(iconsPath + "brush.png"));
            BufferedImage eraserIcon = ImageIO.read(new File(iconsPath + "eraser.png"));
            BufferedImage colorIcon = ImageIO.read(new File(iconsPath + "color.png"));
            BufferedImage fillIcon = ImageIO.read(new File(iconsPath + "bucket.png"));
            BufferedImage shapeIcon = ImageIO.read(new File(iconsPath + "diversity.png"));
            BufferedImage undoIcon = ImageIO.read(new File(iconsPath + "back.png"));

            cursorBtn = createIconButton(cursorIcon, "Курсор");
            brushBtn = createIconButton(brushIcon, "Кисть");
            eraserBtn = createIconButton(eraserIcon, "Стиралка");
            colorPickerBtn = createIconButton(colorIcon, "Выбор цвета");
            fillBtn = createIconButton(fillIcon, "Заливка");
            shapeBtn = createIconButton(shapeIcon, "Фигуры");
            undoBtn = createIconButton(undoIcon, "Отмена");

        } catch (IOException ex) {
            ex.printStackTrace();
            cursorBtn = new JButton("Курсор");
            brushBtn = new JButton("Кисть");
            eraserBtn = new JButton("Стиралка");
            colorPickerBtn = new JButton("Цвет");
            fillBtn = new JButton("Заливка");
            shapeBtn = new JButton("Фигуры");
            undoBtn = new JButton("Отмена");
        }

        toolPanel.add(Box.createVerticalStrut(20));
        toolPanel.add(cursorBtn);
        toolPanel.add(Box.createVerticalStrut(10));
        toolPanel.add(brushBtn);
        toolPanel.add(Box.createVerticalStrut(10));
        toolPanel.add(eraserBtn);
        toolPanel.add(Box.createVerticalStrut(10));
        toolPanel.add(colorPickerBtn);
        toolPanel.add(Box.createVerticalStrut(10));
        toolPanel.add(fillBtn);
        toolPanel.add(Box.createVerticalStrut(10));
        toolPanel.add(shapeBtn);
        toolPanel.add(Box.createVerticalStrut(10));
        toolPanel.add(undoBtn);

        frame.add(toolPanel, BorderLayout.WEST);

        // Обработчики кнопок
        setupButtonHandlers();
    }

    private void setupLayersPanel() {
        layersPanel = new JPanel();
        layersPanel.setLayout(new BorderLayout());
        layersPanel.setBackground(new Color(60, 63, 65));
        layersPanel.setPreferredSize(new Dimension(150, height));
        layersPanel.setBorder(BorderFactory.createEmptyBorder(10, 5, 10, 5));

        // Кнопки управления слоями
        JPanel layersButtonPanel = new JPanel(new GridLayout(1, 3));
        
        JButton addLayerBtn = new JButton("+");
        addLayerBtn.addActionListener(e -> addNewLayer("Слой " + (layers.size() + 1)));
        
        JButton removeLayerBtn = new JButton("-");
        removeLayerBtn.addActionListener(e -> removeSelectedLayer());
        
        JButton toggleVisibilityBtn = new JButton("👁");
        toggleVisibilityBtn.addActionListener(e -> toggleLayerVisibility());
        
        layersButtonPanel.add(addLayerBtn);
        layersButtonPanel.add(removeLayerBtn);
        layersButtonPanel.add(toggleVisibilityBtn);

        layersPanel.add(new JLabel("Слои", SwingConstants.CENTER), BorderLayout.NORTH);
        layersPanel.add(new JScrollPane(layersList), BorderLayout.CENTER);
        layersPanel.add(layersButtonPanel, BorderLayout.SOUTH);

        frame.add(layersPanel, BorderLayout.EAST);
    }

    private void setupDrawingPanel() {
        drawingPanel = new JPanel() {
            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                
                // Создаем композитное изображение из всех видимых слоев
                if (!layers.isEmpty()) {
                    int width = layers.get(0).image.getWidth();
                    int height = layers.get(0).image.getHeight();
                    
                    compositeImage = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
                    Graphics2D g2d = compositeImage.createGraphics();
                    
                    for (Layer layer : layers) {
                        if (layer.visible) {
                            g2d.drawImage(layer.image, 0, 0, null);
                        }
                    }
                    g2d.dispose();

                    // Центрируем изображение
                    int panelWidth = getWidth();
                    int panelHeight = getHeight();
                    imageOffsetX = (panelWidth - width) / 2;
                    imageOffsetY = (panelHeight - height) / 2;

                    g.drawImage(compositeImage, imageOffsetX, imageOffsetY, this);
                }

                // Рисуем форму во время рисования
                if (currentTool == Tool.SHAPE && shapeStartPoint != null && shapeEndPoint != null) {
                    int x1 = shapeStartPoint.x;
                    int y1 = shapeStartPoint.y;
                    int x2 = shapeEndPoint.x;
                    int y2 = shapeEndPoint.y;

                    int x = Math.min(x1, x2);
                    int y = Math.min(y1, y2);
                    int w = Math.abs(x1 - x2);
                    int h = Math.abs(y1 - y2);

                    Graphics2D g2 = (Graphics2D) g.create();
                    g2.setColor(currentColor);
                    g2.setStroke(new BasicStroke(2));

                    if (currentShape == ShapeType.RECTANGLE) {
                        g2.drawRect(x + imageOffsetX, y + imageOffsetY, w, h);
                    } else if (currentShape == ShapeType.OVAL) {
                        g2.drawOval(x + imageOffsetX, y + imageOffsetY, w, h);
                    }

                    g2.dispose();
                }
            }
        };
        drawingPanel.setBackground(new Color(69, 69, 69));
        drawingPanel.setPreferredSize(new Dimension(width, height));

        // Обработчики мыши
        setupMouseHandlers();

        frame.add(drawingPanel, BorderLayout.CENTER);
    }

    private void setupMouseHandlers() {
        drawingPanel.addMouseListener(new MouseAdapter() {
            public void mousePressed(MouseEvent e) {
                if (layers.isEmpty()) return;
                
                int imgX = e.getX() - imageOffsetX;
                int imgY = e.getY() - imageOffsetY;

                if (!isInsideImage(imgX, imgY)) {
                    prevX = -1;
                    prevY = -1;
                    shapeStartPoint = null;
                    shapeEndPoint = null;
                    return;
                }

                Layer activeLayer = layers.get(activeLayerIndex);
                undoStack.push(deepCopy(activeLayer.image));

                if (currentTool == Tool.BRUSH || currentTool == Tool.ERASER) {
                    prevX = imgX;
                    prevY = imgY;
                    drawPoint(imgX, imgY, activeLayer.image);
                } else if (currentTool == Tool.FILL) {
                    int targetColor = activeLayer.image.getRGB(imgX, imgY);
                    int replacementColor = currentColor.getRGB();
                    floodFill(imgX, imgY, targetColor, replacementColor, activeLayer.image);
                    drawingPanel.repaint();
                } else if (currentTool == Tool.SHAPE) {
                    shapeStartPoint = new Point(imgX, imgY);
                    shapeEndPoint = shapeStartPoint;
                }
            }

            public void mouseReleased(MouseEvent e) {
                if (currentTool == Tool.SHAPE && shapeStartPoint != null && shapeEndPoint != null && !layers.isEmpty()) {
                    int x1 = shapeStartPoint.x;
                    int y1 = shapeStartPoint.y;
                    int x2 = shapeEndPoint.x;
                    int y2 = shapeEndPoint.y;

                    int x = Math.min(x1, x2);
                    int y = Math.min(y1, y2);
                    int w = Math.abs(x1 - x2);
                    int h = Math.abs(y1 - y2);

                    Layer activeLayer = layers.get(activeLayerIndex);
                    Graphics2D g2 = activeLayer.image.createGraphics();
                    g2.setColor(currentColor);
                    g2.setStroke(new BasicStroke(brushSize, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));

                    if (currentShape == ShapeType.RECTANGLE) {
                        g2.drawRect(x, y, w, h);
                    } else if (currentShape == ShapeType.OVAL) {
                        g2.drawOval(x, y, w, h);
                    }

                    g2.dispose();
                    drawingPanel.repaint();

                    shapeStartPoint = null;
                    shapeEndPoint = null;
                }
                prevX = -1;
                prevY = -1;
            }
        });

        drawingPanel.addMouseMotionListener(new MouseMotionAdapter() {
            public void mouseDragged(MouseEvent e) {
                if (layers.isEmpty()) return;
                
                int imgX = e.getX() - imageOffsetX;
                int imgY = e.getY() - imageOffsetY;

                if (!isInsideImage(imgX, imgY)) {
                    return;
                }

                Layer activeLayer = layers.get(activeLayerIndex);

                if (currentTool == Tool.BRUSH || currentTool == Tool.ERASER) {
                    if (prevX != -1 && prevY != -1) {
                        Graphics2D g2 = activeLayer.image.createGraphics();

                        if (currentTool == Tool.BRUSH) {
                            g2.setColor(currentColor);
                        } else if (currentTool == Tool.ERASER) {
                            if (activeLayer.image.getColorModel().hasAlpha()) {
                                g2.setComposite(AlphaComposite.Clear);
                            } else {
                                g2.setColor(Color.WHITE);
                            }
                        }

                        g2.setStroke(new BasicStroke(brushSize, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                        g2.drawLine(prevX, prevY, imgX, imgY);
                        g2.dispose();

                        if (currentTool == Tool.ERASER && activeLayer.image.getColorModel().hasAlpha()) {
                            Graphics2D g = activeLayer.image.createGraphics();
                            g.setComposite(AlphaComposite.SrcOver);
                            g.dispose();
                        }

                        prevX = imgX;
                        prevY = imgY;
                        drawingPanel.repaint();
                    }
                } else if (currentTool == Tool.SHAPE) {
                    shapeEndPoint = new Point(imgX, imgY);
                    drawingPanel.repaint();
                }
            }
        });
    }

    private void setupButtonHandlers() {
        cursorBtn.addActionListener(e -> currentTool = Tool.CURSOR);
        brushBtn.addActionListener(e -> currentTool = Tool.BRUSH);
        eraserBtn.addActionListener(e -> currentTool = Tool.ERASER);
        fillBtn.addActionListener(e -> currentTool = Tool.FILL);

        undoBtn.addActionListener(e -> {
            if (!undoStack.isEmpty() && !layers.isEmpty()) {
                layers.get(activeLayerIndex).image = undoStack.pop();
                drawingPanel.repaint();
            }
        });

        colorPickerBtn.addActionListener(e -> {
            Color chosenColor = JColorChooser.showDialog(frame, "Выбор цвета", currentColor);
            if (chosenColor != null) {
                currentColor = chosenColor;
            }
        });

        shapeBtn.addActionListener(e -> {
            currentTool = Tool.SHAPE;
            String[] options = {"Прямоугольник", "Овал"};
            int choice = JOptionPane.showOptionDialog(frame, "Выберите форму", "Фигуры",
                    JOptionPane.DEFAULT_OPTION, JOptionPane.INFORMATION_MESSAGE,
                    null, options, options[0]);

            if (choice == 0) currentShape = ShapeType.RECTANGLE;
            else if (choice == 1) currentShape = ShapeType.OVAL;
        });
    }

    // Методы для работы со слоями
    private void addNewLayer(String name) {
        int width = layers.isEmpty() ? this.width : layers.get(0).image.getWidth();
        int height = layers.isEmpty() ? this.height : layers.get(0).image.getHeight();
        
        Layer newLayer = new Layer(name, width, height);
        layers.add(newLayer);
        layersListModel.addElement(newLayer);
        activeLayerIndex = layers.size() - 1;
        layersList.setSelectedIndex(activeLayerIndex);
        drawingPanel.repaint();
    }

    private void removeSelectedLayer() {
        if (!layers.isEmpty() && activeLayerIndex >= 0 && activeLayerIndex < layers.size()) {
            if (layers.size() > 1) {
                layers.remove(activeLayerIndex);
                layersListModel.remove(activeLayerIndex);
                
                if (activeLayerIndex >= layers.size()) {
                    activeLayerIndex = layers.size() - 1;
                }
                
                if (!layers.isEmpty()) {
                    layersList.setSelectedIndex(activeLayerIndex);
                }
                
                drawingPanel.repaint();
            } else {
                JOptionPane.showMessageDialog(frame, "Нельзя удалить последний слой");
            }
        }
    }

    private void toggleLayerVisibility() {
        if (!layers.isEmpty() && activeLayerIndex >= 0 && activeLayerIndex < layers.size()) {
            Layer layer = layers.get(activeLayerIndex);
            layer.visible = !layer.visible;
            layersList.repaint();
            drawingPanel.repaint();
        }
    }

    // Вспомогательные методы
    private JButton createIconButton(BufferedImage icon, String tooltip) {
        Image scaledIcon = icon.getScaledInstance(30, 30, Image.SCALE_SMOOTH);
        JButton button = new JButton(new ImageIcon(scaledIcon));
        button.setToolTipText(tooltip);
        button.setFocusPainted(false);
        button.setContentAreaFilled(false);
        button.setBorder(BorderFactory.createEmptyBorder(5, 5, 5, 5));
        return button;
    }

    private void drawPoint(int x, int y, BufferedImage targetImage) {
        Graphics2D g2 = targetImage.createGraphics();
        if (currentTool == Tool.BRUSH) {
            g2.setColor(currentColor);
            g2.fillOval(x - brushSize / 2, y - brushSize / 2, brushSize, brushSize);
        } else if (currentTool == Tool.ERASER) {
            if (targetImage.getColorModel().hasAlpha()) {
                g2.setComposite(AlphaComposite.Clear);
                g2.fillOval(x - brushSize / 2, y - brushSize / 2, brushSize, brushSize);
                g2.setComposite(AlphaComposite.SrcOver);
            } else {
                g2.setColor(Color.WHITE);
                g2.fillOval(x - brushSize / 2, y - brushSize / 2, brushSize, brushSize);
            }
        }
        g2.dispose();
        drawingPanel.repaint();
    }

    private void floodFill(int x, int y, int targetColor, int replacementColor, BufferedImage targetImage) {
        if (targetColor == replacementColor) return;

        int width = targetImage.getWidth();
        int height = targetImage.getHeight();
        Stack<Point> stack = new Stack<>();
        stack.push(new Point(x, y));

        while (!stack.isEmpty()) {
            Point p = stack.pop();
            int px = p.x;
            int py = p.y;

            if (px < 0 || px >= width || py < 0 || py >= height) continue;
            if (targetImage.getRGB(px, py) != targetColor) continue;

            targetImage.setRGB(px, py, replacementColor);

            stack.push(new Point(px + 1, py));
            stack.push(new Point(px - 1, py));
            stack.push(new Point(px, py + 1));
            stack.push(new Point(px, py - 1));
        }
    }

    private BufferedImage deepCopy(BufferedImage bi) {
        ColorModel cm = bi.getColorModel();
        boolean isAlphaPremultiplied = cm.isAlphaPremultiplied();
        WritableRaster raster = bi.copyData(null);
        return new BufferedImage(cm, raster, isAlphaPremultiplied, null);
    }

    private boolean isInsideImage(int x, int y) {
        if (layers.isEmpty()) return false;
        return x >= 0 && y >= 0 && x < layers.get(0).image.getWidth() && y < layers.get(0).image.getHeight();
    }

    // Кастомный рендерер для списка слоев
    class LayerListRenderer extends DefaultListCellRenderer {
        @Override
        public Component getListCellRendererComponent(JList<?> list, Object value, int index, 
                                                     boolean isSelected, boolean cellHasFocus) {
            JLabel label = (JLabel) super.getListCellRendererComponent(list, value, index, isSelected, cellHasFocus);
            Layer layer = (Layer) value;
            label.setText(layer.toString());
            label.setForeground(isSelected ? Color.WHITE : layer.visible ? Color.WHITE : Color.GRAY);
            label.setBackground(isSelected ? new Color(70, 70, 70) : new Color(60, 63, 65));
            return label;
        }
    }

    private void createMenu() {
        JMenuBar menuBar = new JMenuBar();
        menuBar.setBackground(new Color(60, 63, 65));

        // Меню Файл
        JMenu fileMenu = new JMenu("Файл");
        fileMenu.setForeground(Color.WHITE);

        JMenuItem newItem = new JMenuItem("Новый...");
        newItem.addActionListener(e -> createNewImageDialog());
        
        JMenuItem openItem = new JMenuItem("Открыть");
        openItem.addActionListener(e -> openImage());
        
        JMenuItem saveItem = new JMenuItem("Сохранить");
        saveItem.addActionListener(e -> saveImage());
        
        JMenuItem exitItem = new JMenuItem("Выход");
        exitItem.addActionListener(e -> System.exit(0));

        fileMenu.add(newItem);
        fileMenu.add(openItem);
        fileMenu.add(saveItem);
        fileMenu.addSeparator();
        fileMenu.add(exitItem);

        // Меню Слои
        JMenu layerMenu = new JMenu("Слои");
        layerMenu.setForeground(Color.WHITE);

        JMenuItem addLayerItem = new JMenuItem("Добавить слой");
        addLayerItem.addActionListener(e -> addNewLayer("Слой " + (layers.size() + 1)));
        
        JMenuItem removeLayerItem = new JMenuItem("Удалить слой");
        removeLayerItem.addActionListener(e -> removeSelectedLayer());
        
        JMenuItem toggleVisibilityItem = new JMenuItem("Переключить видимость");
        toggleVisibilityItem.addActionListener(e -> toggleLayerVisibility());

        layerMenu.add(addLayerItem);
        layerMenu.add(removeLayerItem);
        layerMenu.add(toggleVisibilityItem);

        menuBar.add(fileMenu);
        menuBar.add(layerMenu);
        frame.setJMenuBar(menuBar);
    }

    private void createNewImageDialog() {
        JTextField widthField = new JTextField("800");
        JTextField heightField = new JTextField("600");

        JButton colorButton = new JButton("Выбрать цвет фона");
        final Color[] backgroundColor = {Color.WHITE};

        colorButton.addActionListener(e -> {
            Color chosen = JColorChooser.showDialog(frame, "Цвет фона", backgroundColor[0]);
            if (chosen != null) {
                backgroundColor[0] = chosen;
            }
        });

        JPanel panel = new JPanel(new GridLayout(0, 1));
        panel.add(new JLabel("Ширина:"));
        panel.add(widthField);
        panel.add(new JLabel("Высота:"));
        panel.add(heightField);
        panel.add(colorButton);

        int result = JOptionPane.showConfirmDialog(frame, panel, "Создание изображения",
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.PLAIN_MESSAGE);

        if (result == JOptionPane.OK_OPTION) {
            try {
                int w = Integer.parseInt(widthField.getText());
                int h = Integer.parseInt(heightField.getText());

                if (w <= 0 || h <= 0) throw new NumberFormatException();

                // Очищаем текущие слои
                layers.clear();
                layersListModel.clear();
                undoStack.clear();

                // Создаем новый слой
                addNewLayer("Фон");
                Graphics2D g = layers.get(0).image.createGraphics();
                g.setColor(backgroundColor[0]);
                g.fillRect(0, 0, w, h);
                g.dispose();

                drawingPanel.setPreferredSize(new Dimension(w, h));
                drawingPanel.revalidate();
                drawingPanel.repaint();

            } catch (NumberFormatException ex) {
                JOptionPane.showMessageDialog(frame, "Некорректные размеры");
            }
        }
    }

    private void openImage() {
        JFileChooser jf = new JFileChooser();
        jf.setDialogTitle("Открыть изображение");
        jf.addChoosableFileFilter(new TextFileFilter(".png"));
        jf.addChoosableFileFilter(new TextFileFilter(".jpg"));

        int result = jf.showOpenDialog(frame);
        if (result == JFileChooser.APPROVE_OPTION) {
            try {
                File selectedFile = jf.getSelectedFile();
                BufferedImage loadedImage = ImageIO.read(selectedFile);

                // Очищаем текущие слои
                layers.clear();
                layersListModel.clear();
                undoStack.clear();

                // Создаем новый слой с загруженным изображением
                addNewLayer("Изображение");
                Graphics2D g = layers.get(0).image.createGraphics();
                g.drawImage(loadedImage, 0, 0, null);
                g.dispose();

                drawingPanel.setPreferredSize(new Dimension(loadedImage.getWidth(), loadedImage.getHeight()));
                drawingPanel.revalidate();
                drawingPanel.repaint();

            } catch (IOException ex) {
                JOptionPane.showMessageDialog(frame, "Ошибка загрузки изображения");
            }
        }
    }

    private void saveImage() {
        if (layers.isEmpty()) {
            JOptionPane.showMessageDialog(frame, "Нет изображения для сохранения");
            return;
        }

        JFileChooser jf = new JFileChooser();
        jf.setDialogTitle("Сохранить изображение");
        jf.addChoosableFileFilter(new TextFileFilter(".png"));
        jf.addChoosableFileFilter(new TextFileFilter(".jpg"));

        int result = jf.showSaveDialog(frame);
        if (result == JFileChooser.APPROVE_OPTION) {
            try {
                File file = jf.getSelectedFile();
                String fileName = file.getName();
                String format = "png";

                if (fileName.endsWith(".jpg") || fileName.endsWith(".jpeg")) {
                    format = "jpg";
                } else if (fileName.endsWith(".png")) {
                    format = "png";
                } else {
                    file = new File(file.getAbsolutePath() + "." + format);
                }

                // Сохраняем композитное изображение
                ImageIO.write(compositeImage, format, file);
                JOptionPane.showMessageDialog(frame, "Изображение сохранено");
            } catch (IOException ex) {
                JOptionPane.showMessageDialog(frame, "Ошибка при сохранении изображения");
            }
        }
    }

    static class TextFileFilter extends javax.swing.filechooser.FileFilter {
        String ext;

        public TextFileFilter(String ext) {
            this.ext = ext.toLowerCase();
        }

        public boolean accept(File f) {
            if (f.isDirectory()) {
                return true;
            }
            return f.getName().toLowerCase().endsWith(ext);
        }

        public String getDescription() {
            return "*" + ext;
        }
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> new risovashka());
    }
}