SET @tarefa_horas_realizadas_column_exists = (
    SELECT COUNT(*)
    FROM information_schema.columns
    WHERE table_schema = DATABASE()
      AND table_name = 'tarefa'
      AND column_name = 'horas_realizadas'
);

SET @tarefa_horas_realizadas_migration = IF(
    @tarefa_horas_realizadas_column_exists = 0,
    'ALTER TABLE tarefa ADD COLUMN horas_realizadas DECIMAL(10,2) DEFAULT 0.00',
    'SELECT 1'
);

PREPARE add_tarefa_horas_realizadas_column
    FROM @tarefa_horas_realizadas_migration;
EXECUTE add_tarefa_horas_realizadas_column;
DEALLOCATE PREPARE add_tarefa_horas_realizadas_column;
