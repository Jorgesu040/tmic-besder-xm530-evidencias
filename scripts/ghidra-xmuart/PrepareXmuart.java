// Anotaciones reproducibles sobre copias de analisis; no modifica el firmware.
// Los nombres y prototipos son interpretaciones del analista, no simbolos recuperados.
// @category TMIC
import ghidra.app.script.GhidraScript;
import ghidra.program.model.address.Address;
import ghidra.program.model.data.*;
import ghidra.program.model.listing.*;
import ghidra.program.model.mem.*;
import ghidra.program.model.symbol.SourceType;

public class PrepareXmuart extends GhidraScript {
    private final SourceType source = SourceType.USER_DEFINED;

    private Function function(long value, String name) throws Exception {
        Address address = toAddr(value);
        Function result = getFunctionAt(address);
        if (result == null) {
            disassemble(address);
            result = createFunction(address, name);
        }
        if (result == null) throw new Exception("No se pudo crear funcion en " + address);
        result.setName(name, source);
        return result;
    }

    private void signature(Function f, DataType result, String[] names, DataType[] types)
            throws Exception {
        Parameter[] params = new Parameter[names.length];
        for (int i = 0; i < names.length; i++)
            params[i] = new ParameterImpl(names[i], types[i], currentProgram);
        f.setReturnType(result, source);
        f.replaceParameters(Function.FunctionUpdateType.DYNAMIC_STORAGE_ALL_PARAMS,
                true, source, params);
    }

    private void string(long value, String text, String label) throws Exception {
        Address address = toAddr(value);
        clearListing(address, address.add(text.length()));
        createAsciiString(address, text.length() + 1);
        createLabel(address, label, true);
    }

    private void constantPointer(long value) throws Exception {
        Address start = toAddr(value);
        Address end = start.add(3);
        Memory memory = currentProgram.getMemory();
        MemoryBlock block = memory.getBlock(start);
        if (!block.getStart().equals(start)) memory.split(block, start);
        block = memory.getBlock(start);
        if (block.getEnd().compareTo(end) > 0) memory.split(block, end.add(1));
        block = memory.getBlock(start);
        block.setName("literal_" + Long.toHexString(value));
        block.setWrite(false);
        block.setExecute(false);
        clearListing(start, end);
        createData(start, new PointerDataType(CharDataType.dataType));
    }

    public void run() throws Exception {
        DataType integer = IntegerDataType.dataType;
        DataType charPointer = new PointerDataType(CharDataType.dataType);
        DataType charPointerPointer = new PointerDataType(charPointer);
        if ("boot.bin".equals(currentProgram.getName())) {
            string(0x0801f218L, "xmuart", "str_xmuart");
            string(0x0801f21fL, "xmauto", "str_xmauto");
            string(0x0802227cL, "nfsc", "str_nfsc");
            Function compare = function(0x08017edcL, "compare_strings");
            signature(compare, integer, new String[]{"left", "right"},
                    new DataType[]{charPointer, charPointer});
            Function getenv = function(0x0800af54L, "read_environment");
            signature(getenv, charPointer, new String[]{"name"},
                    new DataType[]{charPointer});
            Function parse = function(0x08018d7cL, "parse_unsigned_value");
            signature(parse, UnsignedIntegerDataType.dataType,
                    new String[]{"text", "end", "base"},
                    new DataType[]{charPointer, charPointerPointer, integer});
            Function setter = function(0x0800a8c0L, "setenv_checked");
            signature(setter, integer, new String[]{"argc", "argv"},
                    new DataType[]{integer, charPointerPointer});
            constantPointer(0x0800aaf0L);
            constantPointer(0x0800aaf4L);
            constantPointer(0x0800aaf8L);
            constantPointer(0x08001008L);
            setEOLComment(toAddr(0x0800a948L), "argv[2]: argumento adicional antes del valor");
            setEOLComment(toAddr(0x0800a958L), "Si coincide, toma argv[3] como valor");
            setEOLComment(toAddr(0x0800a95cL), "Si no coincide, sale sin aplicar el cambio");
            setEOLComment(toAddr(0x08000ef4L), "xmuart ausente: valor por defecto 1");
            setEOLComment(toAddr(0x08000ef8L), "Guardar byte en tag+9");
            function(0x08000e24L, "prepare_xm_boot_tag");
        } else {
            string(0xc039637cL, "null", "str_null_console");
            Function console = function(0xc03e8408L, "console_setup_xm");
            signature(console, integer, new String[]{"requested_console"},
                    new DataType[]{charPointer});
            function(0xc03e4fc4L, "parse_xm_boot_tag");
            Function addConsole = function(0xc001ddc8L, "add_preferred_console_inferred");
            signature(addConsole, integer, new String[]{"name", "index", "options"},
                    new DataType[]{charPointer, integer, charPointer});
            createLabel(toAddr(0xc04289d9L), "uart_silent_flag", true);
            setEOLComment(toAddr(0xc03e8428L), "Comparar indicador de UART con 1");
            setEOLComment(toAddr(0xc03e842cL), "Si no es 1, procesar la consola solicitada");
            setEOLComment(toAddr(0xc03e8430L), "Si es 1, cargar la cadena null");
            setEOLComment(toAddr(0xc03e4fecL), "Leer byte tag+9 entregado por U-Boot");
        }
        println("Anotaciones xmuart completadas: " + currentProgram.getName());
    }
}
