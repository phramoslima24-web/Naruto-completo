package br.narutoui;

/** Grade paginada da tela de configuracoes. */
record Layout(int columns, int rows, int width, int pages) {
    static final int TOP = 24, FOOTER = 48, STEP = 20;

    static Layout of(int screenWidth, int screenHeight, int items) {
        int columns = screenWidth >= 260 ? 2 : 1;
        int width = Math.min(150, (screenWidth - 8 - 4 * (columns - 1)) / columns);
        int rows = Math.max(1, (screenHeight - TOP - FOOTER) / STEP);
        int perPage = rows * columns;
        return new Layout(columns, rows, width, Math.max(1, (items + perPage - 1) / perPage));
    }

    int perPage() {
        return rows * columns;
    }

    int x(int screenWidth, int index) {
        int total = columns * width + (columns - 1) * 4;
        return (screenWidth - total) / 2 + (index % columns) * (width + 4);
    }

    int y(int index) {
        return TOP + (index % perPage()) / columns * STEP;
    }
}
