/****************************************************************************************
 Extension Name: EXT004MI/UpdCRACTR
 Type: ExtendM3Transaction
 Script Author: Amit Powar
 Date: 2026-11-24
 Description:
 Updates the accounting number (EYANBR) in table CRACTR
 for a given transaction date filter.
 EYANBR is part of the primary key, so each matching record is
 locked, deleted and inserted again with the new number. Returns the number of replaced records in ZCNT.

 Revision History:
 Name                    Date             Version          Description of Changes
 Amit Powar              2026-11-24       1.0              Initial development - IRD-INA-00010-CAS3xx Blocco Contabilizzazione CA
 Amit Powar              2026-11-30       1.1              Delete and insert instead of key update; return count (ZCNT)
*****************************************************************************************/
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

public class UpdCRACTR extends ExtendM3Transaction {
  private final MIAPI mi
  private final DatabaseAPI database
  private final ProgramAPI program
  private final MessageAPI message

  private int iCONO
  private String iDIVI
  private int iZTDA

  private static final int BLOCK_ANBR = 99999999
  private static final int MAX_RECORDS = 9900
  private int updatedCount = 0
  private String userLanguage

  public UpdCRACTR(MIAPI mi, DatabaseAPI database, ProgramAPI program, MessageAPI message) {
    this.mi = mi
    this.database = database
    this.program = program
    this.message = message
  }

  public void main() {
    userLanguage = program.getLDAZD().get("LANC") as String

    int currentCompany = program.getLDAZD().CONO

    iCONO = mi.in.get("CONO") == null ? currentCompany : (Integer) mi.in.get("CONO")
    iDIVI = mi.in.get("DIVI") == null ? "" : mi.in.get("DIVI").toString().trim()
    iZTDA = mi.in.get("ZTDA") == null ? 0 : (Integer) mi.in.get("ZTDA")
    
    if(!isValidCompany(iCONO)){
      mi.error(message.getMessage("MVX", userLanguage, "WCO0103", [iCONO.toString()]))
      return 
    }
    if(!isValidDivision(iCONO,iDIVI)){
      mi.error(message.getMessage("MVX", userLanguage, "WDI0103", [iDIVI]))
      return 
    }
    if(!calendarDateExists(iCONO,iDIVI,iZTDA)){
      mi.error(message.getMessage("MVX", userLanguage, "WTD0103", [iZTDA.toString()]))
      return 
    }
    ExpressionFactory expression = database.getExpressionFactory("CRACTR")
    expression = expression.eq("EYANBR", "0")
    expression = expression.and(expression.le("EYACDT", iZTDA.toString()))
    DBAction query = database.table("CRACTR").index("00").matching(expression)
        .selection("EYCONO", "EYDIVI", "EYANBR", "EYEVEN", "EYTRNB", "EYACDT", "EYRORC", "EYCUNO",
            "EYCINO", "EYSUNO", "EYSINO", "EYFACI", "EYWHLO", "EYTRNR", "EYDLIX", "EYPONR",
            "EYPOSX", "EYITNO", "EYMSEQ", "EYPROJ", "EYELNO", "EYREPN", "EYRELP", "EYCEID",
            "EYTRPR", "EYMFCO", "EYACQT", "EYYEA4", "EYRGDT", "EYRGTM", "EYLMDT", "EYCHNO",
            "EYCHID", "EYCFI1", "EYCFC1", "EYLMTS", "EYHACS", "EYBFCI", "EYMWNO", "EYCADT",
            "EYREIT", "EYPANB", "EYCONN", "EYATNR", "EYATNB", "EYMIGI")
        .build()
    DBContainer container = query.getContainer()
    container.set("EYCONO", iCONO)
    container.set("EYDIVI", iDIVI)

    Closure<?> readCallback = { DBContainer readResult ->
      DBAction lockAction = database.table("CRACTR").index("00").build()
      DBContainer lockContainer = lockAction.getContainer()
      lockContainer.set("EYCONO", readResult.get("EYCONO"))
      lockContainer.set("EYDIVI", readResult.get("EYDIVI"))
      lockContainer.set("EYANBR", readResult.get("EYANBR"))
      lockContainer.set("EYEVEN", readResult.get("EYEVEN"))
      lockContainer.set("EYTRNB", readResult.get("EYTRNB"))
      lockContainer.set("EYMSEQ", readResult.get("EYMSEQ"))

      Closure<?> updateCallBack = { LockedResult record ->
        DBAction dbActionInsert = database.table("CRACTR").index("00").build()
        DBContainer insertOperation = dbActionInsert.getContainer()
        insertOperation.set("EYCONO", record.get("EYCONO"))
        insertOperation.set("EYDIVI", record.get("EYDIVI"))
        insertOperation.set("EYANBR", BLOCK_ANBR)
        insertOperation.set("EYEVEN", record.get("EYEVEN"))
        insertOperation.set("EYTRNB", record.get("EYTRNB"))
        insertOperation.set("EYACDT", record.get("EYACDT"))
        insertOperation.set("EYRORC", record.get("EYRORC"))
        insertOperation.set("EYCUNO", record.get("EYCUNO"))
        insertOperation.set("EYCINO", record.get("EYCINO"))
        insertOperation.set("EYSUNO", record.get("EYSUNO"))
        insertOperation.set("EYSINO", record.get("EYSINO"))
        insertOperation.set("EYFACI", record.get("EYFACI"))
        insertOperation.set("EYWHLO", record.get("EYWHLO"))
        insertOperation.set("EYTRNR", record.get("EYTRNR"))
        insertOperation.set("EYDLIX", record.get("EYDLIX"))
        insertOperation.set("EYPONR", record.get("EYPONR"))
        insertOperation.set("EYPOSX", record.get("EYPOSX"))
        insertOperation.set("EYITNO", record.get("EYITNO"))
        insertOperation.set("EYMSEQ", record.get("EYMSEQ"))
        insertOperation.set("EYPROJ", record.get("EYPROJ"))
        insertOperation.set("EYELNO", record.get("EYELNO"))
        insertOperation.set("EYREPN", record.get("EYREPN"))
        insertOperation.set("EYRELP", record.get("EYRELP"))
        insertOperation.set("EYCEID", record.get("EYCEID"))
        insertOperation.set("EYTRPR", record.get("EYTRPR"))
        insertOperation.set("EYMFCO", record.get("EYMFCO"))
        insertOperation.set("EYACQT", record.get("EYACQT"))
        insertOperation.set("EYYEA4", record.get("EYYEA4"))
        insertOperation.set("EYCFI1", record.get("EYCFI1"))
        insertOperation.set("EYCFC1", record.get("EYCFC1"))
        insertOperation.set("EYHACS", record.get("EYHACS"))
        insertOperation.set("EYBFCI", record.get("EYBFCI"))
        insertOperation.set("EYMWNO", record.get("EYMWNO"))
        insertOperation.set("EYCADT", record.get("EYCADT"))
        insertOperation.set("EYREIT", record.get("EYREIT"))
        insertOperation.set("EYPANB", record.get("EYPANB"))
        insertOperation.set("EYCONN", record.get("EYCONN"))
        insertOperation.set("EYATNR", record.get("EYATNR"))
        insertOperation.set("EYATNB", record.get("EYATNB"))
        insertOperation.set("EYMIGI", record.get("EYMIGI"))
        insertOperation.set("EYLMTS", record.get("EYLMTS"))
        insertOperation.set("EYRGDT", record.get("EYRGDT"))
        insertOperation.set("EYRGTM", record.get("EYRGTM"))
        insertOperation.set("EYLMDT",  LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd")).toInteger())
        insertOperation.set("EYCHNO", record.getInt("EYCHNO") + 1)
        insertOperation.set("EYCHID", program.getUser())

        record.delete()

        Closure<?> insertCRACTR = { DBContainer containerCRACTR ->
        }
        if (!dbActionInsert.insert(insertOperation, insertCRACTR)) {
          //Record already exists"
          mi.error(message.getMessage("MVX", userLanguage, "XRE0104", []))
          return
        }
        updatedCount++
      }

      lockAction.readLock(lockContainer, updateCallBack)
    }

    if (!query.readAll(container, 2, MAX_RECORDS, readCallback)) {
      //Record does not exist
      mi.error(message.getMessage("MVX", userLanguage, "XRE0103", []))
      return
    }

    // Return the final count of updated records
    mi.outData.put("ZCNT", String.valueOf(updatedCount))
    mi.write()
  }

  /**
   * Validates that the specified company exists in M3.
   * @return true if the company exists; 
   * otherwise false
   */
  private boolean isValidCompany(int inCONO) {
    DBAction dbActionCMNCMP = database.table("CMNCMP").index("00").selection("JICONO").build()
    DBContainer dbContainerCMNCMP = dbActionCMNCMP.getContainer()
    dbContainerCMNCMP.set("JICONO", inCONO)
    return dbActionCMNCMP.read(dbContainerCMNCMP)
  }
  
  /**
   * Validates that the specified company and division exist in M3 (table CMNDIV).
   * @return true if the division exists for the company; otherwise false
   */
  private boolean isValidDivision(int inCONO, String inDIVI) {
    DBAction dbActionCMNDIV = database.table("CMNDIV").index("00").selection("CCCONO","CCDIVI").build()
    DBContainer dbContainerCMNDIV = dbActionCMNDIV.getContainer()
    dbContainerCMNDIV.set("CCCONO", inCONO)
    dbContainerCMNDIV.set("CCDIVI", inDIVI)
    return dbActionCMNDIV.read(dbContainerCMNDIV)
  }
  
  /**
   * Checks that the given date (yyyyMMdd) exists in the system calendar (CRS900, table CSYCAL)
   * for the given company and division.
   * @return true if the date exists; otherwise false
   */
  private boolean calendarDateExists(int inCONO,String inDIVI,int inDate) {
    DBAction dbAction = database.table("CSYCAL").index("00").selection("CDCONO","CDDIVI","CDYMD8").build()
    DBContainer containerCSYCAL = dbAction.getContainer()
    containerCSYCAL.set("CDCONO", inCONO)
    containerCSYCAL.set("CDDIVI", inDIVI)
    containerCSYCAL.set("CDYMD8", inDate)
    return dbAction.read(containerCSYCAL)
  }
}